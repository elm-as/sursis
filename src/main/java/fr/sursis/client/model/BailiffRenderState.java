package fr.sursis.client.model;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class BailiffRenderState extends LivingEntityRenderState {
    /** Avancement du coup de tampon (saisie), de 0 à 1. */
    public float attackAnim;
    /** Avancement de la révérence de départ, de 0 à 1, ou 0 au repos. */
    public float bowProgress;
}
