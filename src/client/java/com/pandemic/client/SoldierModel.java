package com.pandemic.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

import com.pandemic.SoldierEntity;

public class SoldierModel extends EntityModel<SoldierState> {
	private final ModelPart head;
	private final ModelPart armLeft;
	private final ModelPart armRight;
	private final ModelPart legLeft;
	private final ModelPart legRight;

	public SoldierModel(ModelPart root) {
		super(root);
		head = root.getChild("head");
		armLeft = root.getChild("arm_l");
		armRight = root.getChild("arm_r");
		legLeft = root.getChild("leg_l");
		legRight = root.getChild("leg_r");
	}

	public static LayerDefinition mesh() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F).texOffs(32, 64).addBox(-4.5F, -9F, -4.5F, 9F, 4F, 9F).texOffs(0, 80).addBox(-5F, -5.5F, -5F, 10F, 1F, 10F),
				PartPose.offset(0F, 0F, 0F));
		root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 32).addBox(-4F, 0F, -2F, 8F, 12F, 4F).texOffs(64, 32).addBox(-4.5F, 1F, -2.6F, 9F, 8F, 5F).texOffs(64, 48).addBox(-3F, 1F, 2F, 6F, 8F, 3F).texOffs(96, 32).addBox(-4F, 4F, -3.4F, 2F, 3F, 1F).texOffs(96, 32).addBox(2F, 4F, -3.4F, 2F, 3F, 1F),
				PartPose.offset(0F, 0F, 0F));
		root.addOrReplaceChild("arm_l", CubeListBuilder.create().texOffs(32, 32).addBox(-3F, -2F, -2F, 4F, 12F, 4F),
				PartPose.offset(-5F, 2F, 0F));
		PartDefinition arm = root.addOrReplaceChild("arm_r", CubeListBuilder.create().texOffs(32, 32).addBox(-1F, -2F, -2F, 4F, 12F, 4F),
				PartPose.offset(5F, 2F, 0F));
		arm.addOrReplaceChild("rifle", CubeListBuilder.create().texOffs(96, 32).addBox(0F, 8F, -12F, 2F, 3F, 14F).texOffs(96, 32).addBox(0.5F, 8.5F, -17F, 1F, 1F, 5F).texOffs(96, 32).addBox(0.5F, 11F, -6F, 1F, 4F, 2F).texOffs(96, 64).addBox(0.5F, 9F, 2F, 1F, 4F, 4F),
				PartPose.offset(0F, 0F, 0F));
		arm.addOrReplaceChild("pistol", CubeListBuilder.create().texOffs(96, 32).addBox(0F, 9F, -6F, 2F, 2F, 6F).texOffs(96, 32).addBox(0F, 11F, -2F, 2F, 3F, 2F),
				PartPose.offset(0F, 0F, 0F));
		arm.addOrReplaceChild("bow", CubeListBuilder.create().texOffs(96, 64).addBox(0.5F, 2F, -4F, 1F, 16F, 1F).texOffs(96, 64).addBox(0.5F, 2F, -3F, 1F, 1F, 3F).texOffs(96, 64).addBox(0.5F, 17F, -3F, 1F, 1F, 3F),
				PartPose.offset(0F, 0F, 0F));
		arm.addOrReplaceChild("sword", CubeListBuilder.create().texOffs(96, 32).addBox(0.5F, 9F, -16F, 1F, 3F, 13F).texOffs(96, 64).addBox(0F, 8F, -3F, 2F, 5F, 1F).texOffs(96, 64).addBox(0.5F, 9.5F, -2F, 1F, 2F, 3F),
				PartPose.offset(0F, 0F, 0F));
		root.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(48, 32).addBox(-2F, 0F, -2F, 4F, 12F, 4F).texOffs(96, 32).addBox(-2.2F, 8F, -2.6F, 4.4F, 4F, 5F),
				PartPose.offset(-2F, 12F, 0F));
		root.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(48, 32).addBox(-2F, 0F, -2F, 4F, 12F, 4F).texOffs(96, 32).addBox(-2.2F, 8F, -2.6F, 4.4F, 4F, 5F),
				PartPose.offset(2F, 12F, 0F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	public static LayerDefinition civilianMesh() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F),
				PartPose.offset(0F, 0F, 0F));
		root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 32).addBox(-4F, 0F, -2F, 8F, 12F, 4F),
				PartPose.offset(0F, 0F, 0F));
		root.addOrReplaceChild("arm_l", CubeListBuilder.create().texOffs(32, 32).addBox(-3F, -2F, -2F, 4F, 12F, 4F),
				PartPose.offset(-5F, 2F, 0F));
		PartDefinition arm = root.addOrReplaceChild("arm_r", CubeListBuilder.create().texOffs(32, 32).addBox(-1F, -2F, -2F, 4F, 12F, 4F),
				PartPose.offset(5F, 2F, 0F));
		arm.addOrReplaceChild("rifle", CubeListBuilder.create().texOffs(96, 32).addBox(0F, 8F, -12F, 2F, 3F, 14F).texOffs(96, 32).addBox(0.5F, 8.5F, -17F, 1F, 1F, 5F).texOffs(96, 32).addBox(0.5F, 11F, -6F, 1F, 4F, 2F).texOffs(96, 64).addBox(0.5F, 9F, 2F, 1F, 4F, 4F),
				PartPose.offset(0F, 0F, 0F));
		arm.addOrReplaceChild("pistol", CubeListBuilder.create().texOffs(96, 32).addBox(0F, 9F, -6F, 2F, 2F, 6F).texOffs(96, 32).addBox(0F, 11F, -2F, 2F, 3F, 2F),
				PartPose.offset(0F, 0F, 0F));
		arm.addOrReplaceChild("bow", CubeListBuilder.create().texOffs(96, 64).addBox(0.5F, 2F, -4F, 1F, 16F, 1F).texOffs(96, 64).addBox(0.5F, 2F, -3F, 1F, 1F, 3F).texOffs(96, 64).addBox(0.5F, 17F, -3F, 1F, 1F, 3F),
				PartPose.offset(0F, 0F, 0F));
		arm.addOrReplaceChild("sword", CubeListBuilder.create().texOffs(96, 32).addBox(0.5F, 9F, -16F, 1F, 3F, 13F).texOffs(96, 64).addBox(0F, 8F, -3F, 2F, 5F, 1F).texOffs(96, 64).addBox(0.5F, 9.5F, -2F, 1F, 2F, 3F),
				PartPose.offset(0F, 0F, 0F));
		root.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(48, 32).addBox(-2F, 0F, -2F, 4F, 12F, 4F).texOffs(96, 32).addBox(-2.2F, 8F, -2.6F, 4.4F, 4F, 5F),
				PartPose.offset(-2F, 12F, 0F));
		root.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(48, 32).addBox(-2F, 0F, -2F, 4F, 12F, 4F).texOffs(96, 32).addBox(-2.2F, 8F, -2.6F, 4.4F, 4F, 5F),
				PartPose.offset(2F, 12F, 0F));

		head.addOrReplaceChild("straw", CubeListBuilder.create().texOffs(0, 64).addBox(-6F, -7F, -6F, 12F, 1F, 12F).texOffs(0, 64).addBox(-4F, -10F, -4F, 8F, 3F, 8F), PartPose.ZERO);
		head.addOrReplaceChild("chef", CubeListBuilder.create().texOffs(40, 64).addBox(-3.5F, -14F, -3.5F, 7F, 6F, 7F), PartPose.ZERO);
		head.addOrReplaceChild("hardhat", CubeListBuilder.create().texOffs(80, 80).addBox(-4.5F, -10F, -4.5F, 9F, 3F, 9F).texOffs(80, 80).addBox(-5F, -7.5F, -6F, 10F, 1F, 11F), PartPose.ZERO);
		return LayerDefinition.create(mesh, 128, 128);
	}

	@Override
	public void setupAnim(SoldierState state) {
		super.setupAnim(state);
		float walk = state.walkAnimationPos * 0.66F;
		float power = state.walkAnimationSpeed;
		armRight.getChild("rifle").visible = state.weapon == SoldierEntity.RIFLE;
		armRight.getChild("pistol").visible = state.weapon == SoldierEntity.PISTOL;
		armRight.getChild("bow").visible = state.weapon == SoldierEntity.BOW;
		armRight.getChild("sword").visible = state.weapon == SoldierEntity.SWORD;

		if (state.civilian) {
			head.getChild("straw").visible = state.look == 0;
			head.getChild("chef").visible = state.look == 2;
			head.getChild("hardhat").visible = state.look == 5;
		}
		head.yRot += state.yRot * Mth.DEG_TO_RAD;
		head.xRot += state.xRot * Mth.DEG_TO_RAD;
		legLeft.xRot += Mth.cos(walk) * power * 1.2F;
		legRight.xRot -= Mth.cos(walk) * power * 1.2F;
		if (state.aiming) {
			armRight.xRot += -1.5F + head.xRot;
			armRight.yRot += head.yRot * 0.6F - 0.1F;
			armLeft.xRot += -1.45F + head.xRot;
			armLeft.yRot += 0.6F + head.yRot * 0.6F;
		} else {
			armRight.xRot += -0.35F - Mth.cos(walk) * power * 0.6F;
			armLeft.xRot += Mth.cos(walk) * power * 0.8F;
		}
	}
}
