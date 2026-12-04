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
 * Le Greffier : un vieux squelette voûté en gilet, visière verte de comptable et lunettes,
 * manchettes de lustrine aux avant-bras, plume dans la main droite et tampon dans la gauche.
 * Il écrit sans arrêt, lève la tête quand on le regarde et tamponne à chaque formalité.
 * Les positions de texture doivent rester alignées sur extras/tools/SursisTextures.java.
 */
public class ClerkModel extends EntityModel<ClerkRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Sursis.MODID, "clerk"), "main");

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;

    public ClerkModel(ModelPart root) {
        super(root);
        body = root.getChild("body");
        head = body.getChild("head");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Le corps pivote à la taille : le Greffier est penché sur son registre.
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 23).addBox(-4, -10, -2.5f, 8, 10, 5),     // chemise et gilet
                PartPose.offset(0, 13, 0));

        body.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-3.5f, -7, -3.5f, 7, 7, 7)       // crâne chauve
                        .texOffs(0, 14).addBox(-4, -6, -4, 8, 1, 8)            // bandeau de la visière
                        .texOffs(28, 0).addBox(-4, -6, -8, 8, 1, 4)            // visière de comptable
                        .texOffs(0, 52).addBox(-3.5f, -4.5f, -3.65f, 7, 2, 0), // lunettes
                PartPose.offset(0, -10, 0));

        PartDefinition rightArm = body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                        .texOffs(26, 23).addBox(-1.5f, -1, -1.5f, 3, 10, 3)
                        .texOffs(0, 38).addBox(-2, 4, -2, 4, 4, 4),            // manchette
                PartPose.offset(-5.5f, -9, 0));
        rightArm.addOrReplaceChild("quill", CubeListBuilder.create().texOffs(52, 0).addBox(0, -6, -1.5f, 0, 6, 3),
                PartPose.offsetAndRotation(0, 9, -0.5f, 0.3f, 0, 0));

        PartDefinition leftArm = body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                        .texOffs(38, 23).addBox(-1.5f, -1, -1.5f, 3, 10, 3)
                        .texOffs(16, 38).addBox(-2, 4, -2, 4, 4, 4),
                PartPose.offset(5.5f, -9, 0));
        leftArm.addOrReplaceChild("stamp", CubeListBuilder.create()
                        .texOffs(52, 9).addBox(-0.5f, 0, -0.5f, 1, 2, 1)
                        .texOffs(52, 12).addBox(-1, 2, -1, 2, 1, 2),
                PartPose.offset(0, 8.5f, 0));

        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(32, 38).addBox(-1.5f, 0, -1.5f, 3, 11, 3),
                PartPose.offset(-2, 13, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(44, 38).addBox(-1.5f, 0, -1.5f, 3, 11, 3),
                PartPose.offset(2, 13, 0));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(ClerkRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;

        // Penché sur le registre ; il se redresse un peu quand il regarde quelqu'un.
        float attention = Mth.clamp(1f - Math.abs(state.xRot) / 40f, 0f, 1f);
        body.xRot = 0.35f - attention * 0.15f + Mth.sin(t * 0.04f) * 0.02f;
        head.yRot = state.yRot * Mth.DEG_TO_RAD;
        head.xRot = state.xRot * Mth.DEG_TO_RAD + 0.15f;

        // La plume court sur le papier : petits allers-retours rapides, pauses régulières.
        boolean writing = Mth.sin(t * 0.05f) > -0.3f;
        float scribble = writing ? Mth.sin(t * 0.9f) * 0.12f : 0f;
        rightArm.xRot = -1.05f + scribble * 0.5f;
        rightArm.yRot = 0.25f + scribble;
        rightArm.zRot = 0.05f;
        leftArm.xRot = -0.7f;
        leftArm.yRot = -0.3f;
        leftArm.zRot = -0.05f;

        // Coup de tampon : le bras gauche monte et s'abat sur le registre.
        if (state.stampProgress > 0) {
            float p = state.stampProgress;
            float raise = p < 0.5f ? p / 0.5f : 1f - (p - 0.5f) / 0.5f;
            leftArm.xRot = -0.7f - raise * 1.6f;
            leftArm.yRot = -0.3f + raise * 0.2f;
            head.xRot += raise * 0.2f;
        }
    }
}
