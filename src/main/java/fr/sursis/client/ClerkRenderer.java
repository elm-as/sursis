package fr.sursis.client;

import fr.sursis.Sursis;
import fr.sursis.client.model.ClerkModel;
import fr.sursis.client.model.ClerkRenderState;
import fr.sursis.guichet.ClerkEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

public class ClerkRenderer extends MobRenderer<ClerkEntity, ClerkRenderState, ClerkModel> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Sursis.MODID, "textures/entity/clerk.png");

    public ClerkRenderer(EntityRendererProvider.Context context) {
        super(context, new ClerkModel(context.bakeLayer(ClerkModel.LAYER)), 0.4f);
    }

    @Override
    public ClerkRenderState createRenderState() {
        return new ClerkRenderState();
    }

    @Override
    public void extractRenderState(ClerkEntity entity, ClerkRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.stampProgress = entity.stampProgress(partialTicks);
    }

    @Override
    public Identifier getTextureLocation(ClerkRenderState state) {
        return TEXTURE;
    }
}
