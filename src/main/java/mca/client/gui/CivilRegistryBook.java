package mca.client.gui;

import mca.books.Book;
import mca.books.BookPage;
import mca.core.forge.NetMCA;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Client-side paged civil registry book. Pages are fetched on demand from the
 * server-side village journal, mirroring the high-version CivilRegistryBook.
 */
@SideOnly(Side.CLIENT)
public class CivilRegistryBook extends Book {
    private static final int LINES_PER_PAGE = 14;
    private static int nextRequestId;

    private Integer pending;
    private int journalId = -1;
    private int consumed;
    private int snapshotSize = -1;
    private boolean finished;

    public CivilRegistryBook(Book template) {
        super("civil_registry", template.getTitleKey(), template.getAuthorKey());
        setBackground(template.getBackground())
                .setTextFormatting(template.getTextFormatting())
                .setTextShadow(template.hasTextShadow())
                .setPageTurnSound(template.hasPageTurnSound())
                .setShowPageCount(false);
    }

    @Override
    public int getPageCount() {
        return Math.max(1, getPages().size() + (finished ? 0 : 1));
    }

    @Override
    public BookPage getPage(int index) {
        if (index >= 0 && index < getPages().size()) {
            return getPages().get(index);
        }
        if (index == getPages().size() && !finished && pending == null) {
            pending = ++nextRequestId;
            NetMCA.INSTANCE.sendToServer(new NetMCA.CivilRegistryPage(pending, consumed, snapshotSize, journalId));
        }
        return BookPage.centeredLiteral("...");
    }

    public void receive(NetMCA.CivilRegistryResponse response) {
        if (pending == null || pending != response.getIndex()) {
            return;
        }
        pending = null;
        if (response.getJournalId() < 0) {
            finished = true;
            String noticeKey = journalId < 0 ? "civil_registry.empty" : "civil_registry.unavailable";
            addPage(BookPage.list("", Collections.singletonList(I18n.format(noticeKey)), TextFormatting.BLACK));
            refreshGui();
            return;
        }
        if (journalId >= 0 && journalId != response.getJournalId()) {
            finished = true;
            addPage(BookPage.list("", Collections.singletonList(I18n.format("civil_registry.unavailable")), TextFormatting.BLACK));
            refreshGui();
            return;
        }
        journalId = response.getJournalId();
        snapshotSize = response.getSnapshotSize();
        List<NBTTagCompound> entries = response.getEntries();
        consumed += entries.size();
        finished = entries.isEmpty() || consumed >= snapshotSize;

        Minecraft mc = Minecraft.getMinecraft();
        List<String> lines = new ArrayList<>();
        for (NBTTagCompound entry : entries) {
            String text = formatEntry(entry);
            List<String> wrapped = new ArrayList<>();
            if (mc.fontRenderer != null) {
                wrapped.addAll(mc.fontRenderer.listFormattedStringToWidth(text, 110));
            } else {
                wrapped.add(text);
            }
            boolean first = true;
            for (String line : wrapped) {
                lines.add(first ? line : " " + line);
                first = false;
                if (lines.size() == LINES_PER_PAGE) {
                    addPage(BookPage.list("", new ArrayList<>(lines), TextFormatting.BLACK));
                    lines.clear();
                }
            }
        }
        if (!lines.isEmpty()) {
            addPage(BookPage.list("", new ArrayList<>(lines), TextFormatting.BLACK));
        }
        if (finished && getPages().isEmpty()) {
            addPage(BookPage.list("", Collections.singletonList(I18n.format("civil_registry.no_entries")), TextFormatting.BLACK));
        }
        refreshGui();
    }

    private String formatEntry(NBTTagCompound tag) {
        if (tag == null) {
            return "";
        }
        if (tag.hasKey("literal")) {
            return tag.getString("literal");
        }
        String key = tag.getString("key");
        if (key == null || key.isEmpty()) {
            return "";
        }
        List<String> args = new ArrayList<>();
        if (tag.hasKey("args", 9)) {
            NBTTagList list = tag.getTagList("args", 8);
            for (int i = 0; i < list.tagCount(); i++) {
                args.add(list.getStringTagAt(i));
            }
        }
        return I18n.format(key, (Object[]) args.toArray(new String[0]));
    }

    private void refreshGui() {
        GuiScreen screen = Minecraft.getMinecraft().currentScreen;
        if (screen instanceof GuiMCAWrittenBook) {
            ((GuiMCAWrittenBook) screen).refreshBook();
        }
    }
}
