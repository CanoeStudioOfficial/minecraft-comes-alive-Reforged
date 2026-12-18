package mca.client.render;

import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/** 为每个 RenderPlayer 仅注册一次玩家现代外观覆盖层。 */
@SideOnly(Side.CLIENT)
public class PlayerAppearanceLayerHandler {
    private final Set<RenderPlayer> registered = Collections.newSetFromMap(new IdentityHashMap<>());

    @SubscribeEvent
    public void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        RenderPlayer renderer = event.getRenderer();
        if (registered.add(renderer)) {
            renderer.addLayer(new LayerPlayerAppearance(renderer));
        }
    }
}
