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
 * Le Recouvreur : un colosse voûté en manteau de cuir, casque à visière, épaulières de fer,
 * menottes aux poignets d'où pendent des chaînes, et une lanterne d'âmes à la main gauche.
 * Les positions de texture doivent rester alignées sur extras/tools/SursisTextures.java.
 */
public class CollectorModel extends EntityModel<CollectorRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Sursis.MODID, "collector"), "main");

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightChain;
    private final ModelPart leftChain;
    private final ModelPart beltChain;
    private final ModelPart lantern;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public CollectorModel(ModelPart root) {
        super(root);
        body = root.getChild("body");
        head = body.getChild("head");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        rightChain = rightArm.getChild("chain");
        leftChain = leftArm.getChild("chain");
        lantern = leftArm.getChild("lantern");
        beltChain = body.getChild("belt_chain");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Le corps pivote à la taille, pour pouvoir se voûter sans décoller des jambes.
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-6, -12, -4, 12, 12, 8)     // torse
                        .texOffs(40, 0).addBox(-7, -2, -5, 14, 2, 10)     // ceinturon
                        .texOffs(88, 0).addBox(-6, 0, -4, 12, 5, 8),      // pans du manteau
                PartPose.offset(0, 12, 0));

        body.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(0, 20).addBox(-4, -9, -4, 8, 9, 8)       // casque
                        .texOffs(32, 20).addBox(-1, -11, -4, 2, 2, 8),    // crête
                PartPose.offset(0, -12, 0));

        body.addOrReplaceChild("belt_chain", CubeListBuilder.create().texOffs(120, 37).addBox(0, 0, 0, 1, 7, 1),
                PartPose.offset(3, -1, -5.5f));

        PartDefinition rightArm = body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                        .texOffs(0, 37).addBox(-2, -2, -2, 4, 12, 4)      // bras
                        .texOffs(52, 20).addBox(-3, -4, -3, 6, 4, 6)      // épaulière
                        .texOffs(32, 37).addBox(-3, 7, -3, 6, 2, 6),      // menotte
                PartPose.offset(-8, -10, 0));
        rightArm.addOrReplaceChild("chain", CubeListBuilder.create().texOffs(112, 37).addBox(-0.5f, 0, -0.5f, 1, 8, 1),
                PartPose.offset(0, 9, 0));

        PartDefinition leftArm = body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                        .texOffs(16, 37).addBox(-2, -2, -2, 4, 12, 4)
                        .texOffs(76, 20).addBox(-3, -4, -3, 6, 4, 6)
                        .texOffs(56, 37).addBox(-3, 7, -3, 6, 2, 6),
                PartPose.offset(8, -10, 0));
        leftArm.addOrReplaceChild("chain", CubeListBuilder.create().texOffs(116, 37).addBox(-0.5f, 0, -0.5f, 1, 8, 1),
                PartPose.offset(0, 9, 2.5f));
        leftArm.addOrReplaceChild("lantern", CubeListBuilder.create()
                        .texOffs(104, 20).addBox(-0.5f, 0, -0.5f, 1, 2, 1)  // anse
                        .texOffs(32, 53).addBox(-2, 2, -2, 4, 1, 4)         // chapeau
                        .texOffs(108, 20).addBox(-2, 3, -2, 4, 5, 4),       // corps vitré
                PartPose.offset(0, 10, -1));

        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(80, 37).addBox(-2, 0, -2, 4, 12, 4),
                PartPose.offset(-3, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(96, 37).addBox(-2, 0, -2, 4, 12, 4),
                PartPose.offset(3, 12, 0));

        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(CollectorRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float walk = state.walkAnimationPos;
        float speed = Math.min(state.walkAnimationSpeed, 1f);

        // Démarche lourde : le dos voûté, les épaules qui roulent.
        body.xRot = 0.22f + Mth.sin(t * 0.06f) * 0.02f;
        body.yRot = Mth.cos(walk * 0.6662f) * 0.08f * speed;
        head.xRot = state.xRot * Mth.DEG_TO_RAD - 0.2f;
        head.yRot = state.yRot * Mth.DEG_TO_RAD;

        rightLeg.xRot = Mth.cos(walk * 0.6662f) * 1.1f * speed;
        leftLeg.xRot = Mth.cos(walk * 0.6662f + Mth.PI) * 1.1f * speed;
        rightArm.xRot = Mth.cos(walk * 0.6662f + Mth.PI) * 0.7f * speed - 0.1f;
        leftArm.xRot = Mth.cos(walk * 0.6662f) * 0.5f * speed - 0.25f;
        rightArm.zRot = 0.08f;
        leftArm.zRot = -0.08f;

        // Les chaînes et la lanterne pendent toujours vers le bas et se balancent.
        float sway = Mth.sin(t * 0.12f) * 0.12f + speed * Mth.cos(walk * 0.6662f) * 0.3f;
        rightChain.xRot = -rightArm.xRot - body.xRot + sway;
        leftChain.xRot = -leftArm.xRot - body.xRot - sway;
        lantern.xRot = -leftArm.xRot - body.xRot + sway * 0.6f;
        beltChain.xRot = -body.xRot + sway * 0.8f;

        // Coup de poing à deux mains.
        if (state.attackAnim > 0) {
            float swing = Mth.sin(state.attackAnim * Mth.PI);
            rightArm.xRot -= swing * 1.8f;
            leftArm.xRot -= swing * 1.2f;
            body.xRot += swing * 0.25f;
        }

        // Lancer de chaînes : le bras droit se tend vers la cible puis tire d'un coup sec.
        if (state.chainProgress > 0) {
            float p = state.chainProgress;
            float reach = p < 0.5f ? p * 2f : 1f - (p - 0.5f) * 2f;
            rightArm.xRot = Mth.lerp(reach, rightArm.xRot, -1.7f);
            rightArm.yRot = reach * -0.3f;
            rightChain.xRot = Mth.lerp(reach, rightChain.xRot, 0.0f);
            body.yRot -= reach * 0.3f;
        }
    }
}
