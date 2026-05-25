package com.mendoza.graphics;

/**
 * Modelo de una tubería con espacio para que pasen los jugadores.
 */
public class Tuberia {
    public float x;
    public float gapCentroY;
    
    // Usamos un arreglo para saber si el Jugador 1 [0] o el Jugador 2 [1] ya puntuaron
    public boolean[] puntuada = new boolean[3];

    public Tuberia(float x, float gapCentroY) {
        this.x = x;
        this.gapCentroY = gapCentroY;
    }
}