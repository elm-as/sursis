package fr.sursis.client.model;

import fr.sursis.Sursis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * L'âme fugitive : un spectre translucide sans jambes, qui finit en une queue de brume.
 * Une menotte brisée pend encore à son poignet droit. Au repos, elle se serre la poitrine ;
 * en fuite, elle se penche en avant, les bras traînant derrière, et regarde par-dessus son épaule.
 * Les positions de texture doivent rester alignées sur extras/tools/SursisTextures.java.
 */
public class FugitiveSoulModel extends EntityModel<LivingEntityRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Sursis.MODID, "fugitive_soul"), "main");

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart tail1;
    private final ModelPart tail2;
    private final ModelPart tail3;

    public FugitiveSoulModel(ModelPart root) {
        super(root, RenderTypes::entityTranslucent);
        body = root.getChild("body");
        head = body.getChild("head");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        tail1 = body.getChild("tail1");
        tail2 = tail1.getChild("tail2");
        tail3 = tail2.getChild("tail3");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 16).addBox(-3.5f, -8, -2, 7, 8, 4),
                PartPose.offset(0, 10, 0));
        body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-3, -6, -3, 6, 6, 6),
                PartPose.offset(0, -8, 0));

        // La queue de brume, en trois segments de plus en plus fins.
        PartDefinition tail1 = body.addOrReplaceChild("tail1", CubeListBuilder.create().texOffs(24, 0).addBox(-3, 0, -2, 6, 5, 4),
                PartPose.offset(0, 0, 0));
        PartDefinition tail2 = tail1.addOrReplaceChild("tail2", CubeListBuilder.create().texOffs(24, 9).addBox(-2, 0, -1.5f, 4, 5, 3),
                PartPose.offset(0, 5, 0));
        tail2.addOrReplaceChild("tail3", CubeListBuilder.create().texOffs(44, 0).addBox(-1, 0, -1, 2, 5, 2),
                PartPose.offset(0, 5, 0));

        body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                        .texOffs(0, 28).addBox(-1, -0.5f, -1, 2, 8, 2)
                        .texOffs(16, 28).addBox(-1.5f, 5, -1.5f, 3, 1, 3)       // menotte
                        .texOffs(28, 28).addBox(-0.5f, 6, -0.5f, 1, 3, 1),      // chaîne brisée
                PartPose.offset(-4.5f, -7, 0));
        body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(8, 28).addBox(-1, -0.5f, -1, 2, 8, 2),
                PartPose.offset(4.5f, -7, 0));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(LivingEntityRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float speed = Math.min(state.walkAnimationSpeed * 1.5f, 1f);

        // Elle flotte, un peu au-dessus du sol.
        body.y += -2.5f + Mth.sin(t * 0.1f) * 1.0f;
        body.xRot = speed * 0.55f;

        // En fuite, elle jette des coups d'œil par-dessus son épaule.
        float glance = speed * Mth.sin(t * 0.08f);
        head.yRot = state.yRot * Mth.DEG_TO_RAD + glance * 1.3f;
        head.xRot = state.xRot * Mth.DEG_TO_RAD - speed * 0.3f;

        // Au repos, les bras serrés contre la poitrine ; en fuite, ils traînent derrière elle.
        float hug = 1f - speed;
        rightArm.xRot = Mth.lerp(speed, -1.1f, 1.1f) + Mth.sin(t * 0.15f) * 0.08f;
        leftArm.xRot = Mth.lerp(speed, -1.0f, 1.2f) + Mth.sin(t * 0.15f + 1f) * 0.08f;
        rightArm.zRot = hug * -0.55f + 0.1f;
        leftArm.zRot = hug * 0.55f - 0.1f;
        rightArm.yRot = hug * 0.3f;
        leftArm.yRot = hug * -0.3f;

        // La queue ondule, et s'étire vers l'arrière quand elle file.
        tail1.xRot = 0.1f + speed * 0.4f + Mth.sin(t * 0.2f) * 0.12f;
        tail2.xRot = speed * 0.3f + Mth.sin(t * 0.2f - 0.8f) * 0.2f;
        tail3.xRot = speed * 0.3f + Mth.sin(t * 0.2f - 1.6f) * 0.3f;
        tail2.zRot = Mth.sin(t * 0.13f) * 0.12f;
        tail3.zRot = Mth.sin(t * 0.13f - 0.8f) * 0.18f;
    }
}
