package mca.core.forge;

public class ServerProxy {
    public void registerEntityRenderers() {
        // Server-side, no rendering.
    }

    public void registerEventHandlers() {

    }

    public void registerModelMeshers() {

    }

    public String getLanguageCode() {
        return "en_us";
    }

    public void openBookGui(mca.books.Book book, net.minecraft.item.ItemStack stack) {
        // Client-side only.
    }

    public mca.books.Book createCivilRegistryBook() {
        return null;
    }

    public void openTombstoneEditor(net.minecraft.util.math.BlockPos pos, String text) {
        // Client-side only.
    }

    public void openAdventurerJournal() {
        // Client-side only.
    }
}