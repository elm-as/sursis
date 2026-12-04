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
 * L'huissier du Guichet : grand, maigre et raide, en redingote noire à basques,
 * chapeau haut-de-forme, registre sous le bras gauche et tampon dans la main droite.
 * Les positions de texture doivent rester alignées sur extras/tools/SursisTextures.java.
 */
public class BailiffModel extends EntityModel<BailiffRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Sursis.MODID, "bailiff"), "main");

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart tails;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public BailiffModel(ModelPart root) {
        super(root);
        body = root.getChild("body");
        head = body.getChild("head");
        tails = body.getChild("tails");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(24, 13).addBox(-4, 0, -2, 8, 10, 4)          // redingote
                        .texOffs(0, 41).addBox(-4, 10, -2.5f, 8, 6, 5),       // bas de la redingote
                PartPose.offset(0, 3, 0));
        body.addOrReplaceChild("tails", CubeListBuilder.create().texOffs(26, 41).addBox(-4, 0, 0, 8, 9, 0),
                PartPose.offset(0, 10, 2.6f));

        body.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-3, -7, -3, 6, 7, 6)           // visage
                        .texOffs(24, 0).addBox(-5, -8, -5, 10, 1, 10)        // bord du chapeau
                        .texOffs(0, 13).addBox(-3, -15, -3, 6, 7, 6),        // haut-de-forme
                PartPose.offset(0, 0, 0));

        PartDefinition rightArm = body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                        .texOffs(0, 27).addBox(-1.5f, -1, -1.5f, 3, 11, 3),
                PartPose.offset(-5.5f, 1, 0));
        rightArm.addOrReplaceChild("stamp", CubeListBuilder.create()
                        .texOffs(52, 41).addBox(-0.5f, 0, -0.5f, 1, 2, 1)    // manche du tampon
                        .texOffs(52, 44).addBox(-1, 2, -1, 2, 1, 2),          // semelle encrée
                PartPose.offset(0, 9.5f, 0));

        PartDefinition leftArm = body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                        .texOffs(12, 27).addBox(-1.5f, -1, -1.5f, 3, 11, 3),
                PartPose.offset(5.5f, 1, 0));
        // Le registre, serré contre la hanche, la tranche vers l'avant.
        leftArm.addOrReplaceChild("ledger", CubeListBuilder.create().texOffs(42, 41).addBox(-2, -2.5f, -0.5f, 4, 5, 1),
                PartPose.offsetAndRotation(-1.9f, 6, 0, 0, Mth.HALF_PI, 0));

        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(24, 27).addBox(-1.5f, 0, -1.5f, 3, 11, 3),
                PartPose.offset(-2, 13, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(36, 27).addBox(-1.5f, 0, -1.5f, 3, 11, 3),
                PartPose.offset(2, 13, 0));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(BailiffRenderState state) {
        super.setupAnim(state);
        float walk = state.walkAnimationPos;
        float speed = Math.min(state.walkAnimationSpeed, 1f);

        head.yRot = state.yRot * Mth.DEG_TO_RAD;
        head.xRot = state.xRot * Mth.DEG_TO_RAD;

        // Démarche raide de fonctionnaire : de grandes enjambées, le bras du registre ne bouge pas.
        rightLeg.xRot = Mth.cos(walk * 0.6662f) * 0.9f * speed;
        leftLeg.xRot = Mth.cos(walk * 0.6662f + Mth.PI) * 0.9f * speed;
        rightArm.xRot = Mth.cos(walk * 0.6662f + Mth.PI) * 0.5f * speed;
        leftArm.xRot = -0.05f;
        leftArm.zRot = -0.12f;
        body.xRot = speed * 0.08f;
        tails.xRot = 0.08f + speed * (0.35f + Mth.sin(walk * 0.6662f * 2f) * 0.1f);

        // Coup de tampon (saisie) : le bras monte haut puis s'abat.
        if (state.attackAnim > 0) {
            float p = state.attackAnim;
            float raise = p < 0.4f ? p / 0.4f : 1f - (p - 0.4f) / 0.6f;
            rightArm.xRot = -2.4f * raise - 0.4f;
            head.xRot = Math.max(head.xRot, 0.5f);
            body.xRot += 0.15f * raise;
        }

        // Révérence avant de partir : le chapeau effleuré, le buste incliné.
        if (state.bowProgress > 0) {
            float bow = Mth.sin(state.bowProgress * Mth.PI);
            body.xRot += bow * 0.55f;
            head.xRot += bow * 0.3f;
            rightArm.xRot = Mth.lerp(bow, rightArm.xRot, -2.7f);
            rightArm.zRot = bow * 0.25f;
        }
    }
}
