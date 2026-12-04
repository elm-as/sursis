package fr.sursis.client;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.sursis.Sursis;
import fr.sursis.client.model.CollectorModel;
import fr.sursis.client.model.CollectorRenderState;
import fr.sursis.collector.CollectorEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Le Recouvreur, avec ses yeux et sa lanterne qui brillent même dans l'obscurité. */
public class CollectorRenderer extends MobRenderer<CollectorEntity, CollectorRenderState, CollectorModel> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Sursis.MODID, "textures/entity/collector.png");
    private static final RenderType GLOW = RenderTypes.eyes(Identifier.fromNamespaceAndPath(Sursis.MODID, "textures/entity/collector_glow.png"));

    public CollectorRenderer(EntityRendererProvider.Context context) {
        super(context, new CollectorModel(context.bakeLayer(CollectorModel.LAYER)), 0.8f);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public CollectorRenderState createRenderState() {
        return new CollectorRenderState();
    }

    @Override
    public void extractRenderState(CollectorEntity entity, CollectorRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.attackAnim = entity.getAttackAnim(partialTicks);
        state.chainProgress = entity.chainProgress(partialTicks);
    }

    @Override
    protected void scale(CollectorRenderState state, PoseStack poseStack) {
        poseStack.scale(1.25f, 1.25f, 1.25f);
    }

    @Override
    public Identifier getTextureLocation(CollectorRenderState state) {
        return TEXTURE;
    }
}
