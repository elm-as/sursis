package fr.sursis.client.model;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class CollectorRenderState extends LivingEntityRenderState {
    /** Avancement du coup porté, de 0 à 1. */
    public float attackAnim;
    /** Avancement du lancer de chaînes, de 0 à 1, ou 0 au repos. */
    public float chainProgress;
}
