package com.mendoza.graphics;

import java.nio.ByteBuffer;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/**
 * Utilidad para convertir texto nativo en texturas de OpenGL.
 */
public class TextRenderer {

    public static int crearTexturaTexto(String texto, int size, java.awt.Color color) {
        java.awt.Font fuente = new java.awt.Font("Arial", java.awt.Font.BOLD, size);

        // 1. Calcular medidas exactas del texto
        java.awt.image.BufferedImage imgTmp = new java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g2dTmp = imgTmp.createGraphics();
        g2dTmp.setFont(fuente);
        java.awt.FontMetrics fm = g2dTmp.getFontMetrics();
        int ancho = fm.stringWidth(texto);
        int alto = fm.getHeight();
        g2dTmp.dispose();

        // Prevención de error por textos vacíos
        if (ancho <= 0) ancho = 1;
        if (alto <= 0) alto = 1;

        // 2. Dibujar el texto en la imagen final
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(ancho, alto, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g2d = img.createGraphics();
        g2d.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setFont(fuente);
        g2d.setColor(color);
        g2d.drawString(texto, 0, fm.getAscent());
        g2d.dispose();

        // 3. Extraer píxeles y convertir a bytes para OpenGL
        int[] pixels = new int[ancho * alto];
        img.getRGB(0, 0, ancho, alto, pixels, 0, ancho);

        ByteBuffer buffer = BufferUtils.createByteBuffer(ancho * alto * 4);
        for(int y = 0; y < alto; y++) {
            for(int x = 0; x < ancho; x++) {
                int pixel = pixels[y * ancho + x];
                buffer.put((byte) ((pixel >> 16) & 0xFF)); // R
                buffer.put((byte) ((pixel >> 8) & 0xFF));  // G
                buffer.put((byte) (pixel & 0xFF));         // B
                buffer.put((byte) ((pixel >> 24) & 0xFF)); // A
            }
        }
        buffer.flip();

        // 4. Subir a la GPU
        int texId = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texId);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        // Asegurar alineación de empaquetado para anchuras no múltiplo de 4
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, ancho, alto, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer);
        // Restaurar alineación por defecto
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);

        return texId;
    }
}