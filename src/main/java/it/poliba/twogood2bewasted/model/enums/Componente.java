package it.poliba.twogood2bewasted.model.enums;

import java.util.List;

/**
 * Ordine prestabilito dei 6 componenti interni/esterni per acquisizione CV e calcolo Indice R.
 * Fonte: 64_Diagrammi-UML (CU-12, p. 13).
 */
public enum Componente {
    SCHERMO(0.30f),
    BATTERIA(0.30f),
    SCHEDA_MADRE(Float.NaN),
    SUB_BOARD(0.15f),
    FLEX(0.15f),
    PORTA_USB(0.10f);

    private final float peso;

    Componente(float peso) {
        this.peso = peso;
    }

    public float getPeso() {
        return peso;
    }

    public boolean isCritica() {
        return Float.isNaN(peso);
    }

    public static List<Componente> ordineStandard() {
        return List.of(SCHERMO, BATTERIA, SCHEDA_MADRE, SUB_BOARD, FLEX, PORTA_USB);
    }
}
