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
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * La Mort : une silhouette encapuchonnée qui flotte au-dessus du sol, sans jambes,
 * un crâne au fond de la capuche et une faux qui fait partie du modèle.
 * Les positions de texture doivent rester alignées sur extras/tools/SursisTextures.java.
 */
public class DeathModel extends EntityModel<DeathRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Sursis.MODID, "death"), "main");

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart scythe;
    private final ModelPart tattersFront;
    private final ModelPart tattersBack;

    public DeathModel(ModelPart root) {
        super(root);
        body = root.getChild("body");
        head = body.getChild("head");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        scythe = rightArm.getChild("scythe");
        tattersFront = body.getChild("tatters_front");
        tattersBack = body.getChild("tatters_back");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-5, 0, -3, 10, 12, 6)       // torse
                        .texOffs(32, 0).addBox(-7, -1, -4, 14, 4, 8)      // mantelet
                        .texOffs(0, 18).addBox(-6, 12, -4, 12, 6, 8)      // robe haute
                        .texOffs(40, 18).addBox(-7, 18, -5, 14, 4, 10)    // robe basse
                        .texOffs(48, 76).addBox(-6, 9, -4, 12, 1, 8),     // cordelière
                PartPose.offset(0, 0, 0));

        body.addOrReplaceChild("tatters_front", CubeListBuilder.create().texOffs(0, 32).addBox(-7, 0, 0, 14, 5, 0),
                PartPose.offset(0, 22, -5));
        body.addOrReplaceChild("tatters_back", CubeListBuilder.create().texOffs(28, 32).addBox(-7, 0, 0, 14, 5, 0),
                PartPose.offset(0, 22, 5));

        body.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(0, 40).addBox(-3, -7, -2, 6, 7, 6)       // crâne, en retrait dans la capuche
                        .texOffs(24, 40).addBox(-4, -9, -5, 8, 2, 10)     // capuche : dessus
                        .texOffs(60, 40).addBox(3, -7, -5, 1, 8, 10)      // capuche : côté gauche
                        .texOffs(82, 40).addBox(-4, -7, -5, 1, 8, 10)     // capuche : côté droit
                        .texOffs(104, 40).addBox(-3, -7, 4, 6, 8, 1),     // capuche : arrière
                PartPose.offset(0, -1, 0));

        PartDefinition rightArm = body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                        .texOffs(0, 60).addBox(-2, -1, -2, 4, 9, 4)
                        .texOffs(16, 60).addBox(-1, 8, -1, 2, 6, 2)
                        .texOffs(24, 60).addBox(-1, 13, -2, 2, 2, 3),
                PartPose.offset(-7, 1, 0));
        body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                        .texOffs(34, 60).addBox(-2, -1, -2, 4, 9, 4)
                        .texOffs(50, 60).addBox(-1, 8, -1, 2, 6, 2)
                        .texOffs(58, 60).addBox(-1, 13, -2, 2, 2, 3),
                PartPose.offset(7, 1, 0));

        // La faux, tenue dans la main droite : le manche monte, la lame part vers l'avant puis s'incurve.
        rightArm.addOrReplaceChild("scythe", CubeListBuilder.create()
                        .texOffs(0, 76).addBox(0, -20, 0, 1, 34, 1)
                        .texOffs(8, 76).addBox(0, -21, -8, 1, 2, 8)
                        .texOffs(26, 76).addBox(0, -20, -13, 1, 2, 5)
                        .texOffs(38, 76).addBox(0, -18, -16, 1, 2, 3),
                PartPose.offset(-0.5f, 14, -0.5f));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(DeathRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;

        // Lévitation : la Mort flotte et ondule lentement.
        body.y += -2.0f + Mth.sin(t * 0.08f) * 1.2f;
        body.zRot = Mth.sin(t * 0.05f) * 0.04f;
        body.xRot = 0.08f + Math.min(state.walkAnimationSpeed, 1f) * 0.25f;

        head.yRot = state.yRot * Mth.DEG_TO_RAD;
        head.xRot = state.xRot * Mth.DEG_TO_RAD;

        // Les lambeaux de la robe flottent derrière elle.
        float flutter = Mth.sin(t * 0.17f) * 0.18f;
        tattersFront.xRot = -0.12f - flutter - state.walkAnimationSpeed * 0.3f;
        tattersBack.xRot = 0.2f + flutter + state.walkAnimationSpeed * 0.5f;

        // Repos : faux tenue devant elle, main gauche qui pend en se balançant.
        rightArm.xRot = -0.45f + Mth.sin(t * 0.06f) * 0.05f;
        rightArm.zRot = 0.1f;
        leftArm.xRot = -0.1f + Mth.sin(t * 0.07f + 1f) * 0.08f;
        leftArm.zRot = -0.12f;
        scythe.xRot = 0.45f;

        // Coup de faux : grand arc de haut en bas, le corps accompagne le geste.
        if (state.attackAnim > 0) {
            float swing = Mth.sin(state.attackAnim * Mth.PI);
            float arc = Mth.sin(Mth.sqrt(state.attackAnim) * Mth.PI * 2f);
            rightArm.xRot -= swing * 1.6f;
            rightArm.yRot = arc * 0.5f;
            body.yRot = arc * 0.25f;
            scythe.xRot += swing * 0.6f;
        }

        // Incantation (huissiers spectraux, sablier) : les deux bras levés.
        if (state.castProgress > 0) {
            float lift = Mth.sin(state.castProgress * Mth.PI);
            rightArm.xRot = Mth.lerp(lift, rightArm.xRot, -2.6f);
            leftArm.xRot = Mth.lerp(lift, leftArm.xRot, -2.6f);
            leftArm.zRot -= lift * 0.3f;
            rightArm.zRot += lift * 0.3f;
            head.xRot -= lift * 0.4f;
        }
    }
}
