package fr.sursis.client;

import fr.sursis.Sursis;
import fr.sursis.client.model.FugitiveSoulModel;
import fr.sursis.guichet.FugitiveSoulEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

/** L'âme fugitive : translucide, à peine éclairée de l'intérieur, toujours visible même dans le noir. */
public class FugitiveSoulRenderer extends MobRenderer<FugitiveSoulEntity, LivingEntityRenderState, FugitiveSoulModel> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Sursis.MODID, "textures/entity/fugitive_soul.png");
    private static final RenderType EYES = RenderTypes.eyes(Identifier.fromNamespaceAndPath(Sursis.MODID, "textures/entity/fugitive_soul_eyes.png"));

    public FugitiveSoulRenderer(EntityRendererProvider.Context context) {
        super(context, new FugitiveSoulModel(context.bakeLayer(FugitiveSoulModel.LAYER)), 0.3f);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return EYES;
            }
        });
    }

    @Override
    protected int getBlockLightLevel(FugitiveSoulEntity entity, BlockPos pos) {
        return 12;
    }

    @Override
    public LivingEntityRenderState createRenderState() {
        return new LivingEntityRenderState();
    }

    @Override
    public Identifier getTextureLocation(LivingEntityRenderState state) {
        return TEXTURE;
    }
}
