package mca.core;

import com.google.common.base.Charsets;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.util.StringUtils;
import org.apache.commons.io.IOUtils;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class Localizer {
    private static final Pattern POSITIONAL_PATTERN = Pattern.compile("%(\\d+)\\$s");
    private Map<String, String> localizerMap = new HashMap<>();
    private Map<String, String> dialogueMap = new HashMap<>();
    private static final ArrayList<String> EMPTY_LIST = new ArrayList<>();

    public Localizer() {
        String currentLangCode = "en_us";
        try {
            currentLangCode = MCA.proxy.getLanguageCode();
        } catch (Exception ignored) {
        }

        loadLangFile("/assets/mca/lang/en_us.lang", localizerMap);
        if (!"en_us".equals(currentLangCode)) {
            String langFilePath = String.format("/assets/mca/lang/%s.lang", currentLangCode);
            if (!loadLangFile(langFilePath, localizerMap)) {
                MCA.getLog().warn("Language file not found: " + langFilePath + "; falling back to default language en_us.lang");
            }
        }

        loadDialogueLang(currentLangCode);
    }

    private boolean loadLangFile(String langFilePath, Map<String, String> target) {
        InputStream inStream = StringUtils.class.getResourceAsStream(langFilePath);
        if (inStream == null) {
            return false;
        }
        try {
            List<String> lines = IOUtils.readLines(inStream, Charsets.UTF_8);
            for (String line : lines) {
                if (line.startsWith("#") || line.isEmpty()) continue;
                String[] split = line.split("=", 2); // Keep equals signs in localized values intact.
                if (split.length < 2) continue;
                target.put(split[0], split[1]);
            }
            return true;
        } catch (IOException e) {
            MCA.getLog().error("Failed to initialize language file : " + e.getMessage());
            return false;
        } finally {
            IOUtils.closeQuietly(inStream);
        }
    }

    /**
     * 加载高版本风格数据驱动对话语言文件（assets/mca/dialogues/lang/*.json）。
     */
    private void loadDialogueLang(String langCode) {
        loadDialogueFile("/assets/mca/dialogues/lang/en_us.json", dialogueMap);
        if (!"en_us".equals(langCode)) {
            String path = String.format("/assets/mca/dialogues/lang/%s.json", langCode);
            if (!loadDialogueFile(path, dialogueMap)) {
                MCA.getLog().warn("Dialogue language file not found: " + path + "; falling back to en_us.json");
            }
        }
    }

    private boolean loadDialogueFile(String path, Map<String, String> target) {
        InputStream stream = StringUtils.class.getResourceAsStream(path);
        if (stream == null) {
            return false;
        }
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            JsonElement root = new JsonParser().parse(reader);
            if (root != null && root.isJsonObject()) {
                for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject().entrySet()) {
                    if (entry.getValue() != null && entry.getValue().isJsonPrimitive()) {
                        target.put(entry.getKey(), entry.getValue().getAsString());
                    }
                }
            }
            return true;
        } catch (Exception e) {
            MCA.getLog().warn("Failed to initialize dialogue language file : " + path, e);
            return false;
        }
    }

    public String localize(String key, String... vars) {
        ArrayList<String> list = new ArrayList<>();
        Collections.addAll(list, vars);
        return localize(key, vars != null ? list : EMPTY_LIST);
    }

    public String localize(String key, ArrayList<String> vars) {
        String result = localizerMap.get(key);
        if (result != null) {
            return parseVars(result, vars).replaceAll("\\\\", "");
        }

        // 先在高版本对话语言中查找精确键或 /N 变体，避免误匹配对话选项标签
        String dialogueResult = findVariant(dialogueMap, key, vars);
        if (dialogueResult != null) {
            return dialogueResult;
        }

        result = key;
        List<String> responses = localizerMap.entrySet().stream()
                .filter(entry -> entry.getKey().contains(key))
                .map(Map.Entry::getValue)
                .collect(Collectors.toList());
        if (responses.isEmpty()) {
            responses = dialogueMap.entrySet().stream()
                    .filter(entry -> entry.getKey().contains(key))
                    .map(Map.Entry::getValue)
                    .collect(Collectors.toList());
        }
        if (!responses.isEmpty()) {
            result = responses.get(new Random().nextInt(responses.size()));
        }
        return parseVars(result, vars).replaceAll("\\\\", "");
    }

    /**
     * 高版本对话语言查找：支持精确键、key/N 随机变体，找不到时返回 null 以便前缀回退。
     */
    public String localizeDialogueOrNull(String key, String... vars) {
        ArrayList<String> list = new ArrayList<>();
        if (vars != null) {
            Collections.addAll(list, vars);
        }
        return localizeDialogueOrNull(key, list);
    }

    public String localizeDialogueOrNull(String key, ArrayList<String> vars) {
        if (key == null || key.isEmpty()) {
            return null;
        }
        String result = findVariant(dialogueMap, key, vars);
        if (result == null) {
            result = findVariant(localizerMap, key, vars);
        }
        return result;
    }

    private String findVariant(Map<String, String> map, String key, ArrayList<String> vars) {
        if (map.containsKey(key)) {
            return parseVars(map.get(key), vars).replaceAll("\\\\", "");
        }
        List<String> responses = map.entrySet().stream()
                .filter(entry -> entry.getKey().startsWith(key + "/"))
                .map(Map.Entry::getValue)
                .collect(Collectors.toList());
        if (!responses.isEmpty()) {
            return parseVars(responses.get(new Random().nextInt(responses.size())), vars).replaceAll("\\\\", "");
        }
        return null;
    }

    private String parseVars(String str, ArrayList<String> vars) {
        int index = 1;
        if (MCA.getInstance() != null) {
            String supporter = MCA.getInstance().getRandomSupporter();
            str = str.replace("%Supporter%", supporter).replace("%supporter%", supporter);
        }

        // 高版本对话语言使用 %1$s、%2$s 等定位参数
        if (str.contains("$s")) {
            Matcher matcher = POSITIONAL_PATTERN.matcher(str);
            StringBuffer buffer = new StringBuffer();
            while (matcher.find()) {
                int position = Integer.parseInt(matcher.group(1)) - 1;
                String replacement = position >= 0 && position < vars.size() ? vars.get(position) : "";
                matcher.appendReplacement(buffer, Matcher.quoteReplacement(replacement));
            }
            matcher.appendTail(buffer);
            str = buffer.toString();
        }

        // Handle %v1%, %v2%, etc.
        String varString = "%v" + index + "%";
        while (str.contains("%v") && index < 10) {
            try {
                str = str.replace(varString, vars.get(index - 1));
            } catch (IndexOutOfBoundsException e) {
                str = str.replace(varString, "");
                MCA.getLog().warn("Failed to substitute variables : " + varString + " in string : " + str);
            } finally {
                index++;
                varString = "%v" + index + "%";
            }
        }

        // Handle %s (standard Minecraft/Java format)
        if (str.contains("%s")) {
            for (String var : vars) {
                str = str.replaceFirst("%s", Matcher.quoteReplacement(var));
            }
        }

        return str;
    }
}
