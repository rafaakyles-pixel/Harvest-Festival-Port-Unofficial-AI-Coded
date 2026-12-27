package harvestfestival.animals.client;

import harvestfestival.core.HfCore;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Ported from {@code ModelHarvestSheep} (wooly, sheared, and child meshes, 128x64 UV layout). */
public final class HfSheepModel extends EntityModel<HfSheepRenderState> {
    public static final ModelLayerLocation WOOLY_LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "sheep"), "wooly");
    public static final ModelLayerLocation SHEARED_LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "sheep"), "sheared");
    public static final ModelLayerLocation CHILD_LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "sheep"), "child");

    private final ModelPart head;
    private final ModelPart earLeft;
    private final ModelPart earRight;
    private final ModelPart neck;
    private final ModelPart hair;
    private final ModelPart hornLeft;
    private final ModelPart hornRight;
    private final ModelPart frontLeftLeg;
    private final ModelPart frontRightLeg;
    private final ModelPart backLeftLeg;
    private final ModelPart backRightLeg;

    public HfSheepModel(ModelPart root, boolean child) {
        super(root);
        this.head = root.getChild("head");
        this.earLeft = root.getChild("ear_left");
        this.earRight = root.getChild("ear_right");
        this.neck = root.getChild("neck");
        this.hair = child ? null : root.getChild("hair");
        this.hornLeft = child ? null : root.getChild("horn_left");
        this.hornRight = child ? null : root.getChild("horn_right");
        this.frontLeftLeg = root.getChild("front_left_leg");
        this.frontRightLeg = root.getChild("front_right_leg");
        this.backLeftLeg = root.getChild("back_left_leg");
        this.backRightLeg = root.getChild("back_right_leg");
    }

    public static LayerDefinition createWoolyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head",
                CubeListBuilder.create().texOffs(0, 33).addBox(-5.0F, -6.0F, -5.0F, 10, 10, 4),
                PartPose.offset(0.0F, 14.0F, -8.0F));
        root.addOrReplaceChild("body_middle",
                CubeListBuilder.create().texOffs(64, 19).addBox(-4.0F, -11.0F, -9.0F, 10, 2, 14),
                PartPose.offset(-1.0F, 19.0F, 0.0F));
        root.addOrReplaceChild("body_top",
                CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -13.0F, -10.0F, 10, 2, 14),
                PartPose.offset(-1.0F, 19.0F, 0.0F));
        root.addOrReplaceChild("hair",
                CubeListBuilder.create().texOffs(71, 40).addBox(-6.0F, -7.0F, -5.0F, 12, 1, 4),
                PartPose.offset(0.0F, 14.0F, -8.0F));
        root.addOrReplaceChild("horn_left",
                CubeListBuilder.create().texOffs(64, 10).addBox(5.0F, -6.0F, -4.0F, 4, 4, 2),
                PartPose.offset(0.0F, 14.0F, -8.0F));
        root.addOrReplaceChild("neck",
                CubeListBuilder.create().texOffs(0, 22).addBox(-6.0F, -4.0F, -1.0F, 12, 6, 1),
                PartPose.offset(0.0F, 14.0F, -8.0F));
        root.addOrReplaceChild("body",
                CubeListBuilder.create().texOffs(22, 33).addBox(-5.0F, -9.0F, -8.0F, 12, 10, 15),
                PartPose.offset(-1.0F, 19.0F, 0.0F));
        root.addOrReplaceChild("back_right_leg",
                CubeListBuilder.create().texOffs(0, 52).addBox(0.0F, 0.0F, 0.0F, 3, 6, 3),
                PartPose.offset(-5.0F, 18.0F, 3.0F));
        root.addOrReplaceChild("front_left_leg",
                CubeListBuilder.create().texOffs(0, 52).addBox(0.0F, 0.0F, 0.0F, 3, 6, 3),
                PartPose.offset(2.0F, 18.0F, -7.0F));
        root.addOrReplaceChild("body_left",
                CubeListBuilder.create().texOffs(38, 8).addBox(7.0F, -8.0F, -7.0F, 2, 8, 13),
                PartPose.offset(-1.0F, 19.0F, 0.0F));
        root.addOrReplaceChild("back_left_leg",
                CubeListBuilder.create().texOffs(0, 52).addBox(0.0F, 0.0F, 0.0F, 3, 6, 3),
                PartPose.offset(2.0F, 18.0F, 3.0F));
        root.addOrReplaceChild("front_right_leg",
                CubeListBuilder.create().texOffs(0, 52).addBox(0.0F, 0.0F, 0.0F, 3, 6, 3),
                PartPose.offset(-5.0F, 18.0F, -7.0F));
        root.addOrReplaceChild("horn_right",
                CubeListBuilder.create().mirror().texOffs(64, 10).addBox(-9.0F, -6.0F, -4.0F, 4, 4, 2),
                PartPose.offset(0.0F, 14.0F, -8.0F));
        root.addOrReplaceChild("body_right",
                CubeListBuilder.create().texOffs(38, 8).addBox(-7.0F, -8.0F, -7.0F, 2, 8, 13),
                PartPose.offset(-1.0F, 19.0F, 0.0F));
        root.addOrReplaceChild("body_back",
                CubeListBuilder.create().texOffs(95, 5).addBox(-4.0F, -8.0F, 6.0F, 10, 8, 2),
                PartPose.offset(-1.0F, 19.0F, 0.0F));
        root.addOrReplaceChild("ear_right",
                CubeListBuilder.create().mirror().texOffs(64, 0).addBox(-9.0F, -3.0F, -4.0F, 5, 3, 2),
                PartPose.offsetAndRotation(0.0F, 14.0F, -8.0F, 0.0F, 0.0F, -0.18203784098300857F));
        root.addOrReplaceChild("ear_left",
                CubeListBuilder.create().texOffs(64, 0).addBox(3.0F, -3.0F, -4.0F, 5, 3, 2),
                PartPose.offsetAndRotation(0.0F, 14.0F, -8.0F, 0.0F, 0.0F, 0.18203784098300857F));
        return LayerDefinition.create(mesh, 128, 64);
    }

    public static LayerDefinition createShearedLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("front_left_leg",
                CubeListBuilder.create().texOffs(0, 52).addBox(0.0F, 0.0F, 0.0F, 3, 6, 3),
                PartPose.offset(2.0F, 18.0F, -7.0F));
        root.addOrReplaceChild("back_left_leg",
                CubeListBuilder.create().texOffs(0, 52).addBox(0.0F, 0.0F, 0.0F, 3, 6, 3),
                PartPose.offset(2.0F, 18.0F, 3.0F));
        root.addOrReplaceChild("tail",
                CubeListBuilder.create().texOffs(64, 20).addBox(-0.4F, -6.0F, 7.0F, 3, 3, 2),
                PartPose.offset(-1.0F, 19.0F, 0.0F));
        root.addOrReplaceChild("front_right_leg",
                CubeListBuilder.create().texOffs(0, 52).addBox(0.0F, 0.0F, 0.0F, 3, 6, 3),
                PartPose.offset(-5.0F, 18.0F, -7.0F));
        root.addOrReplaceChild("body_top",
                CubeListBuilder.create().texOffs(64, 19).addBox(-4.0F, -10.0F, -9.0F, 10, 1, 14),
                PartPose.offset(-1.0F, 19.0F, 0.0F));
        root.addOrReplaceChild("back_right_leg",
                CubeListBuilder.create().texOffs(0, 52).addBox(0.0F, 0.0F, 0.0F, 3, 6, 3),
                PartPose.offset(-5.0F, 18.0F, 3.0F));
        root.addOrReplaceChild("body_middle",
                CubeListBuilder.create().texOffs(64, 40).addBox(-4.4F, -9.0F, -8.0F, 11, 8, 15),
                PartPose.offset(-1.0F, 19.0F, 0.0F));
        root.addOrReplaceChild("hair",
                CubeListBuilder.create().texOffs(71, 35).addBox(-6.0F, -7.0F, -5.0F, 12, 1, 4),
                PartPose.offset(0.0F, 14.0F, -8.0F));
        root.addOrReplaceChild("ear_right",
                CubeListBuilder.create().mirror().texOffs(64, 0).addBox(-9.0F, -3.0F, -4.0F, 5, 3, 2),
                PartPose.offsetAndRotation(0.0F, 14.0F, -8.0F, 0.0F, 0.0F, -0.18203784098300857F));
        root.addOrReplaceChild("ear_left",
                CubeListBuilder.create().texOffs(64, 0).addBox(3.0F, -3.0F, -4.0F, 5, 3, 2),
                PartPose.offsetAndRotation(0.0F, 14.0F, -8.0F, 0.0F, 0.0F, 0.18203784098300857F));
        root.addOrReplaceChild("head",
                CubeListBuilder.create().texOffs(0, 33).addBox(-5.0F, -6.0F, -5.0F, 10, 10, 4),
                PartPose.offset(0.0F, 14.0F, -8.0F));
        root.addOrReplaceChild("neck",
                CubeListBuilder.create().texOffs(0, 22).addBox(-6.0F, -4.0F, -1.0F, 12, 6, 1),
                PartPose.offset(0.0F, 14.0F, -8.0F));
        root.addOrReplaceChild("horn_left",
                CubeListBuilder.create().texOffs(64, 10).addBox(5.0F, -6.0F, -4.0F, 4, 4, 2),
                PartPose.offset(0.0F, 14.0F, -8.0F));
        root.addOrReplaceChild("horn_right",
                CubeListBuilder.create().mirror().texOffs(64, 10).addBox(-9.0F, -6.0F, -4.0F, 4, 4, 2),
                PartPose.offset(0.0F, 14.0F, -8.0F));
        return LayerDefinition.create(mesh, 128, 64);
    }

    public static LayerDefinition createChildLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head",
                CubeListBuilder.create().texOffs(0, 33).addBox(-5.0F, -7.0F, -4.0F, 10, 10, 4, new CubeDeformation(-1.0F)),
                PartPose.offset(0.0F, 14.0F, -8.0F));
        root.addOrReplaceChild("child_body_middle",
                CubeListBuilder.create().texOffs(64, 40).addBox(-3.4F, -9.0F, -8.0F, 9, 8, 12),
                PartPose.offset(-1.0F, 19.0F, 0.0F));
        root.addOrReplaceChild("front_left_leg",
                CubeListBuilder.create().texOffs(0, 52).addBox(0.0F, 0.0F, 0.0F, 3, 7, 3),
                PartPose.offset(1.0F, 17.0F, -7.0F));
        root.addOrReplaceChild("ear_left",
                CubeListBuilder.create().texOffs(64, 0).addBox(3.0F, -4.0F, -3.0F, 5, 3, 2, new CubeDeformation(-0.5F)),
                PartPose.offsetAndRotation(0.0F, 14.0F, -8.0F, 0.0F, 0.0F, 0.18203784098300857F));
        root.addOrReplaceChild("front_right_leg",
                CubeListBuilder.create().texOffs(0, 52).addBox(0.0F, 0.0F, 0.0F, 3, 7, 3),
                PartPose.offset(-4.0F, 17.0F, -7.0F));
        root.addOrReplaceChild("child_body_top",
                CubeListBuilder.create().texOffs(64, 19).addBox(-3.5F, -10.0F, -9.0F, 9, 1, 11),
                PartPose.offset(-1.0F, 19.0F, 0.0F));
        root.addOrReplaceChild("neck",
                CubeListBuilder.create().texOffs(0, 22).addBox(-4.0F, -4.0F, -1.0F, 8, 6, 1),
                PartPose.offset(0.0F, 14.0F, -8.0F));
        root.addOrReplaceChild("ear_right",
                CubeListBuilder.create().mirror().texOffs(64, 0).addBox(-8.0F, -4.0F, -3.0F, 5, 3, 2, new CubeDeformation(-0.5F)),
                PartPose.offsetAndRotation(0.0F, 14.0F, -8.0F, 0.0F, 0.0F, -0.18203784098300857F));
        root.addOrReplaceChild("child_tail",
                CubeListBuilder.create().texOffs(64, 20).addBox(-0.4F, -6.0F, 4.0F, 3, 3, 2),
                PartPose.offset(-1.0F, 19.0F, 0.0F));
        root.addOrReplaceChild("back_left_leg",
                CubeListBuilder.create().texOffs(0, 52).addBox(0.0F, 0.0F, 0.0F, 3, 7, 3),
                PartPose.offset(1.0F, 17.0F, 0.5F));
        root.addOrReplaceChild("back_right_leg",
                CubeListBuilder.create().texOffs(0, 52).addBox(0.0F, 0.0F, 0.0F, 3, 7, 3),
                PartPose.offset(-4.0F, 17.0F, 0.5F));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(HfSheepRenderState state) {
        super.setupAnim(state);
        float headX = state.xRot * (float) (Math.PI / 360.0);
        float headY = state.yRot * (float) (Math.PI / 720.0);
        this.head.xRot = headX;
        this.head.yRot = headY;
        this.earLeft.xRot = headX;
        this.earLeft.yRot = headY;
        this.earRight.xRot = headX;
        this.earRight.yRot = headY;
        this.neck.xRot = headX;
        this.neck.yRot = headY;
        if (this.hair != null) {
            this.hair.xRot = headX;
            this.hair.yRot = headY;
        }
        if (this.hornLeft != null && this.hornRight != null) {
            this.hornLeft.xRot = headX;
            this.hornLeft.yRot = headY;
            this.hornRight.xRot = headX;
            this.hornRight.yRot = headY;
        }
        float pos = state.walkAnimationPos;
        float speed = state.walkAnimationSpeed;
        this.frontLeftLeg.xRot = Mth.cos(pos * 0.6662F) * 1.4F * speed;
        this.frontRightLeg.xRot = Mth.cos(pos * 0.6662F + (float) Math.PI) * 1.4F * speed;
        this.backLeftLeg.xRot = Mth.cos(pos * 0.6662F + (float) Math.PI) * 1.4F * speed;
        this.backRightLeg.xRot = Mth.cos(pos * 0.6662F) * 1.4F * speed;
    }
}
