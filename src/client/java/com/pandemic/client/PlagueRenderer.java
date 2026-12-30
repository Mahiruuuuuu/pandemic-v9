package com.pandemic.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

import com.pandemic.Kind;
import com.pandemic.Pandemic;
import com.pandemic.PlagueEntity;

public class PlagueRenderer extends MobRenderer<PlagueEntity, PlagueState, PlagueModel> {
	private final Identifier texture;

	public PlagueRenderer(EntityRendererProvider.Context context, Kind kind) {
		super(context, new PlagueModel(context.bakeLayer(PandemicClient.BODY)), 0.5F);
		texture = Pandemic.id("textures/entity/" + kind.id + ".png");
		RenderType eyes = RenderTypes.eyes(Pandemic.id("textures/entity/" + kind.id + "_eyes.png"));
		this.addLayer(new EyesLayer<PlagueState, PlagueModel>(this) {
			@Override
			public RenderType renderType() {
				return eyes;
			}
		});
	}

	@Override
	public PlagueState createRenderState() {
		return new PlagueState();
	}

	@Override
	public void extractRenderState(PlagueEntity entity, PlagueState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.gear = entity.gear();
		state.kind = entity.kind().ordinal();
		state.stab = entity.isStabbing();
	}

	@Override
	public Identifier getTextureLocation(PlagueState state) {
		return texture;
	}
}
