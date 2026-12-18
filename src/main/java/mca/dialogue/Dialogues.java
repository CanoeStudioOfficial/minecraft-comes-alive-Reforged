package mca.dialogue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mca.core.MCA;
import mca.core.Localizer;
import mca.core.forge.NetMCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.data.PlayerHistory;
import mca.enums.EnumDialogueType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextComponentString;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * 高版本风格数据驱动对话管理器。
 * 从 assets/mca/dialogues/*.json 加载问题与回答，并处理服务器端对话流程。
 */
public class Dialogues {
    private static final String[] DEFAULT_FILES = {
            "adopt", "adventurer", "apologize", "chat", "chat.topic", "divorce", "first", "first.question",
            "flirt", "greet", "hire", "hug", "joke", "kiss", "main", "procreate",
            "rock_paper_scissor", "root", "rumors", "story"
    };

    private static Dialogues INSTANCE;

    private final Map<String, Question> questions = new HashMap<>();
    private boolean loaded;

    private Dialogues() {
        try {
            load();
        } catch (Throwable t) {
            MCA.getLog().error("Failed to load data-driven dialogues", t);
        }
    }

    public static Dialogues getInstance() {
        if (INSTANCE == null) {
            INSTANCE = new Dialogues();
        }
        return INSTANCE;
    }

    public void ensureLoaded() {
        if (!loaded) {
            load();
        }
    }

    public Question getQuestion(String id) {
        ensureLoaded();
        return id == null ? null : questions.get(id);
    }

    public Map<String, Question> getQuestions() {
        ensureLoaded();
        return questions;
    }

    public void load() {
        questions.clear();
        loaded = true;

        List<String> fileNames = new ArrayList<>();
        String index = readResourceText("assets/mca/dialogues/_index.txt");
        if (index != null) {
            for (String line : index.split("\\r?\\n")) {
                String name = line.replace("\uFEFF", "").trim();
                if (!name.isEmpty() && !name.startsWith("#")) {
                    fileNames.add(name.endsWith(".json") ? name.substring(0, name.length() - 5) : name);
                }
            }
        }
        if (fileNames.isEmpty()) {
            Collections.addAll(fileNames, DEFAULT_FILES);
        }

        for (String name : fileNames) {
            loadBundled(name);
        }

        // config/mca/dialogues 下的 JSON 可作为覆盖/注入（与高版本数据包注入一致）
        File folder = new File("config/mca/dialogues");
        if (folder.isDirectory()) {
            File[] files = folder.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isFile() && file.getName().toLowerCase(Locale.ENGLISH).endsWith(".json")) {
                        String name = file.getName();
                        name = name.substring(0, name.length() - 5);
                        try (Reader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
                            loadDialogue(name, reader);
                        } catch (Exception e) {
                            MCA.getLog().warn("Failed to load dialogue override {}", file.getName(), e);
                        }
                    }
                }
            }
        }
    }

    private void loadBundled(String name) {
        String path = "assets/mca/dialogues/" + name + ".json";
        InputStream stream = Dialogues.class.getClassLoader().getResourceAsStream(path);
        if (stream == null) {
            MCA.getLog().warn("Dialogue resource not found: {}", path);
            return;
        }
        try (Reader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            loadDialogue(name, reader);
        } catch (Exception e) {
            MCA.getLog().warn("Failed to load dialogue resource {}", path, e);
        }
    }

    private void loadDialogue(String id, Reader reader) {
        JsonElement element = new JsonParser().parse(reader);
        if (element == null || !element.isJsonObject()) {
            return;
        }
        JsonObject object = element.getAsJsonObject();
        if (!object.has("answers") || !object.get("answers").isJsonArray()) {
            MCA.getLog().warn("Dialogue {} is not properly formatted, not loading", id);
            return;
        }
        Question question = Question.fromJson(id, object);
        if (questions.containsKey(id)) {
            question.merge(questions.get(id));
        }
        question.getAnswers().sort(Comparator.comparingInt(Answer::getPriority));
        questions.put(id, question);
    }

    private String readResourceText(String path) {
        InputStream stream = Dialogues.class.getClassLoader().getResourceAsStream(path);
        if (stream == null) {
            return null;
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            StringBuilder builder = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line).append('\n');
            }
            return builder.toString();
        } catch (Exception e) {
            return null;
        }
    }

    public void handleInit(EntityVillagerMCA villager, EntityPlayerMP player) {
        ensureLoaded();
        Question root = getQuestion("root");
        if (root == null) {
            MCA.getLog().warn("Root dialogue question is missing");
            return;
        }
        if (root.isAuto()) {
            Answer answer = root.getRandomAnswer();
            if (answer != null) {
                selectAnswer(villager, player, root.getName(), answer.getName());
            } else {
                stop(player);
            }
        } else {
            showQuestion(villager, player, root);
        }
    }

    public void selectAnswer(EntityVillagerMCA villager, EntityPlayerMP player, String questionId, String answerId) {
        ensureLoaded();
        Question question = getQuestion(questionId);
        if (question == null) {
            MCA.getLog().warn("Player {} selected unknown dialogue question '{}'", player.getName(), questionId);
            return;
        }
        Answer answer = question.getAnswer(answerId);
        if (answer == null) {
            MCA.getLog().warn("Player {} selected unknown answer '{}' for question '{}'", player.getName(), answerId, questionId);
            return;
        }
        if (!answer.isValidForConstraint(Constraint.allMatching(villager, player))) {
            MCA.getLog().warn("Player {} selected unavailable answer '{}' for question '{}'", player.getName(), answerId, questionId);
            return;
        }
        if (answer.getResults().isEmpty()) {
            stop(player);
            return;
        }

        int total = 0;
        List<Analysis> analysisList = new LinkedList<>();
        for (Result result : answer.getResults()) {
            Analysis analysis = result.getChances(villager, player);
            analysisList.add(analysis);
            total += Math.max(0, analysis.getTotal());
        }

        int chosen = -1;
        int randomValue = total <= 0 ? 0 : (villager.world != null ? villager.world.rand : new Random()).nextInt(total);
        int remaining = randomValue;
        for (Analysis ignored : analysisList) {
            chosen++;
            remaining -= Math.max(0, ignored.getTotal());
            if (remaining < 0) {
                break;
            }
        }
        if (chosen < 0 || chosen >= answer.getResults().size()) {
            chosen = 0;
        }

        Actions actions = answer.getResults().get(chosen).getActions();
        actions.trigger(villager, player);
    }

    public void showQuestion(EntityVillagerMCA villager, EntityPlayerMP player, Question question) {
        List<String> answers = question.getValidAnswers(player, villager);
        NetMCA.INSTANCE.sendTo(new NetMCA.InteractionDialogueResponse(question.getName(), answers), player);
        String text = resolveText(villager, player, Question.getTranslationKey(question.getName()));
        sendQuestionResponse(villager, player, text, question.isSilent());
    }

    public void next(EntityVillagerMCA villager, EntityPlayerMP player, String id) {
        if (id == null || id.isEmpty()) {
            stop(player);
            return;
        }
        Question newQuestion = getQuestion(id);
        if (newQuestion != null) {
            if (newQuestion.isAuto()) {
                Answer randomAnswer = newQuestion.getRandomAnswer();
                if (randomAnswer != null) {
                    selectAnswer(villager, player, newQuestion.getName(), randomAnswer.getName());
                } else {
                    stop(player);
                }
            } else {
                showQuestion(villager, player, newQuestion);
            }
            if (newQuestion.isCloseScreen()) {
                stop(player);
            }
        } else {
            String text = resolveText(villager, player, Question.getTranslationKey(id));
            sendQuestionResponse(villager, player, text, false);
            stop(player);
        }
    }

    public void say(EntityVillagerMCA villager, EntityPlayerMP player, String id) {
        if (id == null || id.isEmpty()) {
            return;
        }
        String text = resolveText(villager, player, Question.getTranslationKey(id));
        sendQuestionResponse(villager, player, text, false);
    }

    public void stop(EntityPlayerMP player) {
        if (player != null) {
            NetMCA.INSTANCE.sendTo(new NetMCA.InteractionDialogueResponse("", Collections.<String>emptyList()), player);
        }
    }

    public void sendQuestionResponse(EntityVillagerMCA villager, EntityPlayerMP player, String text, boolean silent) {
        String message = text == null ? "" : text;
        if (villager.get(EntityVillagerMCA.IS_INFECTED)) {
            message = "???";
        }
        NetMCA.INSTANCE.sendTo(new NetMCA.InteractionDialogueQuestionResponse(message, silent), player);
        if (!silent) {
            player.sendMessage(new TextComponentString(villager.getDisplayName().getFormattedText() + ": " + message));
        }
    }

    /**
     * 按高版本语言键规则解析对话文本：优先尝试对话类型/年龄/职业/人格前缀，再回退到基础键。
     */
    public String resolveText(EntityVillagerMCA villager, EntityPlayer player, String baseKey) {
        Localizer localizer = MCA.getLocalizer();
        if (localizer == null || baseKey == null) {
            return baseKey;
        }
        List<String> prefixes = new ArrayList<>();
        if (player != null) {
            PlayerHistory history = villager.getPlayerHistoryFor(player.getUniqueID());
            EnumDialogueType type = history == null ? EnumDialogueType.ADULT : history.getDialogueType();
            if (type != null) {
                prefixes.add(type.getId());
            }
        } else {
            prefixes.add("adult");
        }

        String age = villager.getCurrentAgeStateForMCA().name().toLowerCase(Locale.ENGLISH);
        if (!prefixes.contains(age)) {
            prefixes.add(age);
        }
        if (villager.getPersonality() != null) {
            String personality = villager.getPersonality().getId();
            if (!prefixes.contains(personality)) {
                prefixes.add(personality);
            }
        }
        String profession = professionPath(villager);
        if (!profession.isEmpty() && !prefixes.contains(profession)) {
            prefixes.add(profession);
        }
        if (!prefixes.contains("adult")) {
            prefixes.add("adult");
        }

        String playerName = player == null ? "" : player.getName();
        for (String prefix : prefixes) {
            String value = localizer.localizeDialogueOrNull(prefix + "." + baseKey, playerName);
            if (value != null) {
                return value;
            }
        }
        String value = localizer.localizeDialogueOrNull(baseKey, playerName);
        if (value != null) {
            return value;
        }
        if (!baseKey.startsWith("dialogue.")) {
            String old = localizer.localize(baseKey, playerName);
            if (!baseKey.equals(old)) {
                return old;
            }
        }
        return baseKey;
    }

    private static String professionPath(EntityVillagerMCA villager) {
        if (villager.getProfessionForge() == null || villager.getProfessionForge().getRegistryName() == null) {
            return "";
        }
        if (villager.getProfessionForge() == mca.core.minecraft.ProfessionsMCA.guard
                && mca.core.minecraft.ProfessionsMCA.isGuardArcherCareer(villager.getVanillaCareer())) {
            return "archer";
        }
        ResourceLocation name = villager.getProfessionForge().getRegistryName();
        return name == null ? "" : name.getPath().toLowerCase(Locale.ENGLISH);
    }
}
