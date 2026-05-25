package com.mendoza.graphics;

/**
 * Representa a un pájaro controlado por un jugador en el juego.
 */
public class Jugador {
    public float y = 0.0f;
    public float velY = 0.0f;
    public int puntaje = 0;
    public boolean muerto = false;
    public boolean prevSalto = false;
    
    // Propiedades únicas
    public int teclaSalto1;
    public int teclaSalto2;
    public int teclaSalto3;
    public float r, g, b;   // Color del cuerpo

    public Jugador(int tecla1, int tecla2, int tecla3, float r, float g, float b) {
        this.teclaSalto1 = tecla1;
        this.teclaSalto2 = tecla2;
        this.teclaSalto3 = tecla3;
        this.r = r;
        this.g = g;
        this.b = b;
    }
}