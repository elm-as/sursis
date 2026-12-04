package fr.sursis.client;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.sursis.Sursis;
import fr.sursis.bailiff.BailiffEntity;
import fr.sursis.client.model.BailiffModel;
import fr.sursis.client.model.BailiffRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** L'huissier, avec une lueur violette au fond des orbites. */
public class BailiffRenderer extends MobRenderer<BailiffEntity, BailiffRenderState, BailiffModel> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Sursis.MODID, "textures/entity/bailiff.png");
    private static final RenderType EYES = RenderTypes.eyes(Identifier.fromNamespaceAndPath(Sursis.MODID, "textures/entity/bailiff_eyes.png"));

    public BailiffRenderer(EntityRendererProvider.Context context) {
        super(context, new BailiffModel(context.bakeLayer(BailiffModel.LAYER)), 0.45f);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return EYES;
            }
        });
    }

    @Override
    public BailiffRenderState createRenderState() {
        return new BailiffRenderState();
    }

    @Override
    public void extractRenderState(BailiffEntity entity, BailiffRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.attackAnim = entity.getAttackAnim(partialTicks);
        state.bowProgress = entity.bowProgress(partialTicks);
    }

    @Override
    protected void scale(BailiffRenderState state, PoseStack poseStack) {
        poseStack.scale(0.9f, 0.9f, 0.9f);
    }

    @Override
    public Identifier getTextureLocation(BailiffRenderState state) {
        return TEXTURE;
    }
}
