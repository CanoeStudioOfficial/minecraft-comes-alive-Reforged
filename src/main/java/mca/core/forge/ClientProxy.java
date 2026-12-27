package mca.core.forge;

import mca.client.render.RenderReaperFactory;
import mca.client.render.RenderVillagerFactory;
import mca.client.render.RenderZombieVillagerFactory;
import mca.client.render.RenderTombstone;
import mca.core.minecraft.BlocksMCA;
import mca.core.minecraft.ItemsMCA;
import mca.entity.EntityBanditMCA;
import mca.entity.EntityGrimReaper;
import mca.entity.EntityVillagerMCA;
import mca.entity.EntityZombieVillagerMCA;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import mca.tile.TileTombstone;

public class ClientProxy extends ServerProxy {
    @Override
    public void registerEntityRenderers() {
        RenderingRegistry.registerEntityRenderingHandler(EntityVillagerMCA.class, RenderVillagerFactory.INSTANCE);
        RenderingRegistry.registerEntityRenderingHandler(EntityBanditMCA.class, RenderVillagerFactory.INSTANCE);
        RenderingRegistry.registerEntityRenderingHandler(EntityGrimReaper.class, RenderReaperFactory.INSTANCE);
        RenderingRegistry.registerEntityRenderingHandler(EntityZombieVillagerMCA.class, RenderZombieVillagerFactory.INSTANCE);
        RenderingRegistry.registerEntityRenderingHandler(mca.entity.EntityAncientCultist.class,
                manager -> new mca.client.render.RenderZombieVillagerMCA(manager));
        RenderingRegistry.registerEntityRenderingHandler(mca.entity.EntityCribMCA.class, mca.client.render.RenderCribMCA::new);
        RenderingRegistry.registerEntityRenderingHandler(mca.entity.EntityFishingBobberMCA.class, mca.client.render.RenderFishingBobberMCA::new);
        ClientRegistry.bindTileEntitySpecialRenderer(TileTombstone.class, new RenderTombstone());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new mca.client.render.PlayerAppearanceLayerHandler());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new mca.client.render.PlayerAppearanceReloadHandler());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new mca.client.render.BlueprintPreviewRenderer());
    }

    @Override
    public void registerModelMeshers() {
        ItemsMCA.registerModelMeshers();
        BlocksMCA.registerModelMeshers();
    }

    @Override
    public String getLanguageCode() {
        return Minecraft.getMinecraft().getLanguageManager().getCurrentLanguage().getLanguageCode();
    }

    @Override
    public void openBookGui(mca.books.Book book, net.minecraft.item.ItemStack stack) {
        Minecraft.getMinecraft().displayGuiScreen(new mca.client.gui.GuiMCAWrittenBook(book, stack));
    }

    @Override
    public mca.books.Book createCivilRegistryBook() {
        return new mca.client.gui.CivilRegistryBook(mca.books.Books.CIVIL_REGISTRY);
    }

    @Override
    public void openTombstoneEditor(net.minecraft.util.math.BlockPos pos, String text) {
        Minecraft.getMinecraft().displayGuiScreen(new mca.client.gui.GuiTombstoneEdit(pos, text));
    }

    @Override
    public void openAdventurerJournal() {
        if (Minecraft.getMinecraft().player != null) {
            Minecraft.getMinecraft().player.playSound(mca.core.minecraft.SoundsMCA.ui_journal_open, 0.8F, 1.0F);
        }
        Minecraft.getMinecraft().displayGuiScreen(new mca.client.gui.GuiAdventurerJournal());
    }
}
