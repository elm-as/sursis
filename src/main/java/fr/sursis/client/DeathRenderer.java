package fr.sursis.client;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.sursis.Sursis;
import fr.sursis.client.model.DeathModel;
import fr.sursis.client.model.DeathRenderState;
import fr.sursis.death.DeathEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** La Mort, une fois et demie plus grande qu'un joueur, avec des yeux qui brillent dans le noir de la capuche. */
public class DeathRenderer extends MobRenderer<DeathEntity, DeathRenderState, DeathModel> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Sursis.MODID, "textures/entity/death.png");
    private static final RenderType EYES = RenderTypes.eyes(Identifier.fromNamespaceAndPath(Sursis.MODID, "textures/entity/death_eyes.png"));
    private static final RenderType EYES_FURY = RenderTypes.eyes(Identifier.fromNamespaceAndPath(Sursis.MODID, "textures/entity/death_eyes_fury.png"));

    public DeathRenderer(EntityRendererProvider.Context context) {
        super(context, new DeathModel(context.bakeLayer(DeathModel.LAYER)), 0.9f);
        addLayer(new EyesLayer<>(this) {
            private DeathRenderState current;

            @Override
            public void submit(PoseStack poseStack, net.minecraft.client.renderer.SubmitNodeCollector collector, int light,
                               DeathRenderState state, float yRot, float xRot) {
                current = state;
                super.submit(poseStack, collector, light, state, yRot, xRot);
            }

            @Override
            public RenderType renderType() {
                return current != null && current.phase >= 3 ? EYES_FURY : EYES;
            }
        });
    }

    @Override
    public DeathRenderState createRenderState() {
        return new DeathRenderState();
    }

    @Override
    public void extractRenderState(DeathEntity entity, DeathRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.attackAnim = entity.getAttackAnim(partialTicks);
        state.castProgress = entity.castProgress(partialTicks);
        state.phase = entity.phase();
    }

    @Override
    protected void scale(DeathRenderState state, PoseStack poseStack) {
        poseStack.scale(1.5f, 1.5f, 1.5f);
    }

    @Override
    public Identifier getTextureLocation(DeathRenderState state) {
        return TEXTURE;
    }
}
