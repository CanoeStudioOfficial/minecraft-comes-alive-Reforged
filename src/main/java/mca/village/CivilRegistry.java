package mca.village;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Persistent civil journal of a village, ported from the high-version CivilRegistryManager.
 * Entries are stored newest-first and grouped into 14-line pages.
 */
public class CivilRegistry {
    public static final int PAGE_ENTRIES = 14;

    public static class Entry {
        private final String key;
        private final String literal;
        private final List<String> args;
        private final long time;

        private Entry(String key, String literal, List<String> args, long time) {
            this.key = key == null ? "" : key;
            this.literal = literal == null ? "" : literal;
            this.args = args == null ? Collections.<String>emptyList() : args;
            this.time = time;
        }

        public static Entry translatable(String key, String... args) {
            List<String> list = new ArrayList<>();
            if (args != null) {
                for (String arg : args) {
                    list.add(arg == null ? "" : arg);
                }
            }
            return new Entry(key, "", list, System.currentTimeMillis());
        }

        public static Entry literal(String text) {
            return new Entry("", text == null ? "" : text, Collections.<String>emptyList(), System.currentTimeMillis());
        }

        public static Entry fromNbt(NBTTagCompound nbt) {
            String key = nbt.getString("key");
            String literal = nbt.getString("literal");
            List<String> args = new ArrayList<>();
            if (nbt.hasKey("args", 9)) {
                NBTTagList list = nbt.getTagList("args", 8);
                for (int i = 0; i < list.tagCount(); i++) {
                    args.add(list.getStringTagAt(i));
                }
            }
            return new Entry(key, literal, args, nbt.getLong("time"));
        }

        public NBTTagCompound toNbt() {
            NBTTagCompound nbt = new NBTTagCompound();
            if (!literal.isEmpty()) {
                nbt.setString("literal", literal);
            } else {
                nbt.setString("key", key);
                NBTTagList list = new NBTTagList();
                for (String arg : args) {
                    list.appendTag(new NBTTagString(arg));
                }
                nbt.setTag("args", list);
            }
            nbt.setLong("time", time);
            return nbt;
        }

        public boolean isLiteral() {
            return !literal.isEmpty();
        }

        public String getKey() {
            return key;
        }

        public String getLiteral() {
            return literal;
        }

        public List<String> getArgs() {
            return args;
        }

        public long getTime() {
            return time;
        }
    }

    private final LinkedList<Entry> entries = new LinkedList<>();
    private int revision;
    private final transient Map<UUID, Integer> readerRevisions = new HashMap<>();

    public void addEntry(Entry entry) {
        if (entry == null) {
            return;
        }
        entries.addFirst(entry);
        revision++;
    }

    public void addText(String key, String... args) {
        addEntry(Entry.translatable(key, args));
    }

    public void addLiteral(String text) {
        addEntry(Entry.literal(text));
    }

    public int getEntryCount() {
        return entries.size();
    }

    public int getRevision() {
        return revision;
    }

    public boolean openReader(UUID player) {
        if (player != null) {
            readerRevisions.put(player, revision);
        }
        return true;
    }

    public boolean continueReader(UUID player) {
        if (player == null) {
            return false;
        }
        Integer stored = readerRevisions.get(player);
        return stored != null && stored == revision;
    }

    /**
     * Returns up to {@link #PAGE_ENTRIES} entries starting at {@code from}.
     */
    public List<Entry> getPage(int from, int to) {
        if (from < 0 || from >= entries.size() || to <= from) {
            return Collections.emptyList();
        }
        int count = Math.min(PAGE_ENTRIES, Math.min(to - from, entries.size() - from));
        List<Entry> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            result.add(entries.get(from + i));
        }
        return result;
    }

    public List<Entry> getAllEntries() {
        return Collections.unmodifiableList(new ArrayList<>(entries));
    }

    @Nullable
    public Entry getLatestEntry() {
        return entries.isEmpty() ? null : entries.getFirst();
    }

    public NBTTagCompound writeToNbt() {
        NBTTagCompound nbt = new NBTTagCompound();
        nbt.setInteger("revision", revision);
        NBTTagList list = new NBTTagList();
        for (Entry entry : entries) {
            list.appendTag(entry.toNbt());
        }
        nbt.setTag("entries", list);
        return nbt;
    }

    public void readFromNbt(NBTTagCompound nbt) {
        entries.clear();
        readerRevisions.clear();
        revision = nbt.getInteger("revision");
        if (nbt.hasKey("entries", 9)) {
            NBTTagList list = nbt.getTagList("entries", 10);
            for (int i = 0; i < list.tagCount(); i++) {
                entries.add(Entry.fromNbt(list.getCompoundTagAt(i)));
            }
        }
    }
}
