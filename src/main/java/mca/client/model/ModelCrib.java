package mca.client.model;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;

public class ModelCrib extends ModelBase {
    private final ModelRenderer crib;

    public ModelCrib() {
        textureWidth = 88;
        textureHeight = 60;
        crib = new ModelRenderer(this, 0, 0);

        // Base
        addBox(crib, 0, 0, -9.5F, 1.0F, -12.5F, 19, 2, 25, false);

        // Bars
        addBox(crib, 0, 4, 8.5F, -10.0F, -11.5F, 0, 11, 23, false);
        addBox(crib, 46, 49, -8.5F, -10.0F, 11.5F, 17, 11, 0, false);
        addBox(crib, 0, 4, -8.5F, -10.0F, -11.5F, 0, 11, 23, false);
        addBox(crib, 46, 49, -8.5F, -10.0F, -11.5F, 17, 11, 0, false);

        // Frame
        addBox(crib, 25, 27, 7.5F, -11.0F, -10.5F, 2, 1, 21, false);
        addBox(crib, 50, 30, -7.5F, -11.0F, 10.5F, 15, 1, 2, false);
        addBox(crib, 50, 27, -7.5F, -11.0F, -12.5F, 15, 1, 2, false);
        addBox(crib, 25, 27, -9.5F, -11.0F, -10.5F, 2, 1, 21, true);

        // Legs
        addBox(crib, 0, 0, 7.5F, -11.0F, -12.5F, 2, 12, 2, false);
        addBox(crib, 0, 0, 7.5F, -11.0F, 10.5F, 2, 12, 2, false);
        addBox(crib, 9, 0, 7.5F, 3.0F, 10.5F, 2, 3, 2, false);
        addBox(crib, 9, 0, -9.5F, 3.0F, 10.5F, 2, 3, 2, true);
        addBox(crib, 9, 0, -9.5F, 3.0F, -12.5F, 2, 3, 2, false);
        addBox(crib, 9, 0, 7.5F, 3.0F, -12.5F, 2, 3, 2, true);
        addBox(crib, 0, 0, -9.5F, -11.0F, 10.5F, 2, 12, 2, true);
        addBox(crib, 0, 0, -9.5F, -11.0F, -12.5F, 2, 12, 2, true);
    }

    private void addBox(ModelRenderer renderer, int u, int v, float x, float y, float z,
                        int sx, int sy, int sz, boolean mirror) {
        renderer.setTextureOffset(u, v);
        renderer.mirror = mirror;
        renderer.addBox(x, y, z, sx, sy, sz);
        renderer.mirror = false;
    }

    @Override
    public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks,
                       float netHeadYaw, float headPitch, float scale) {
        crib.render(scale);
    }
}
