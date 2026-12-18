package mca.client.render;

import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** 资源包重载时清空玩家外观动态贴图缓存。 */
@SideOnly(Side.CLIENT)
public class PlayerAppearanceReloadHandler {
    @SubscribeEvent
    public void onTextureStitch(TextureStitchEvent.Pre event) {
        PlayerAppearanceTextureCache.clear();
    }
}
