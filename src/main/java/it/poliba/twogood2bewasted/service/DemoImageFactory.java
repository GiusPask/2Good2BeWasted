package it.poliba.twogood2bewasted.service;

import it.poliba.twogood2bewasted.model.enums.Componente;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Genera immagini PNG reali (240x160) per le 6 componenti interne/esterne dello smartphone.
 * I difetti sono resi visivamente (crepe rosse critiche, usura ambra, rumore lieve) così che
 * AnalisiComputerVision li ispezioni direttamente sui pixel RGB.
 */
public final class DemoImageFactory {
    public enum LivelloDanno {
        INTEGRO,
        LIEVE,
        MEDIO,
        CRITICO,
        RUMORE_BASSO
    }

    private DemoImageFactory() {}

    public static byte[] generaPngComponente(Componente componente, LivelloDanno livello) {
        return generaPngComponente(componente, livello, 0);
    }

    public static byte[] generaPngComponente(Componente componente, LivelloDanno livello, int seed) {
        int w = 240;
        int h = 160;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // Sfondo tecnico neutro stile laboratorio QC
        g.setColor(baseColor(componente, seed));
        g.fillRect(0, 0, w, h);

        // Griglia di riferimento componente
        g.setColor(new Color(46, 68, 92));
        for (int x = 20; x < w; x += 20) g.drawLine(x, 0, x, h);
        for (int y = 20; y < h; y += 20) g.drawLine(0, y, w, y);

        // Sagoma stilizzata del componente
        g.setColor(new Color(90, 125, 150));
        g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(26, 28, 188, 104, 14, 14);
        g.setColor(new Color(62, 92, 118));
        g.fillRoundRect(34, 36, 172, 88, 10, 10);

        // Overlay difetto reale analizzato da AnalisiComputerVision
        switch (livello) {
            case INTEGRO -> {
                // Nessun difetto cromatico critico
                g.setColor(new Color(46, 204, 113));
                g.drawRoundRect(30, 32, 180, 96, 12, 12);
            }
            case RUMORE_BASSO -> {
                // Micro-riflesso che resta sotto soglia confidenza NMS (test RNF-03)
                g.setColor(new Color(235, 150, 30));
                g.fillOval(110 + (seed % 20), 70, 20, 16);
            }
            case LIEVE -> {
                // Usura / graffio ambra (~9-11% dell'area)
                g.setColor(new Color(235, 165, 35));
                g.fillRoundRect(52 + (seed % 14), 48, 86, 46, 10, 10);
                g.setStroke(new BasicStroke(4f));
                g.drawLine(45, 95, 170, 52);
            }
            case MEDIO -> {
                // Crepa / ossidazione media rossa (~6-8% dell'area)
                g.setColor(new Color(220, 45, 45));
                g.fillRoundRect(70 + (seed % 10), 48, 62, 42, 8, 8);
                g.setStroke(new BasicStroke(5f));
                g.drawLine(50, 42, 155, 112);
            }
            case CRITICO -> {
                // Danno grave/esteso rosso (> 16% dell'area)
                g.setColor(new Color(225, 32, 32));
                g.fillRoundRect(46, 38, 124, 72, 10, 10);
                g.setStroke(new BasicStroke(6f));
                g.drawLine(36, 32, 204, 128);
                g.drawLine(204, 32, 36, 128);
            }
        }

        // Etichetta tecnica
        g.setFont(new Font("SansSerif", Font.BOLD, 12));
        g.setColor(new Color(230, 240, 250));
        g.drawString(componente.name() + " | " + livello.name(), 12, 18);

        g.dispose();

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            ImageIO.write(img, "png", baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Errore generazione immagine PNG demo", e);
        }
    }

    public static Map<Componente, byte[]> generaSetCompleto(LivelloDanno defaultLivello, Map<Componente, LivelloDanno> overrides) {
        return generaSetCompleto(defaultLivello, overrides, 0);
    }

    public static Map<Componente, byte[]> generaSetCompleto(LivelloDanno defaultLivello, Map<Componente, LivelloDanno> overrides, int seed) {
        Map<Componente, byte[]> out = new LinkedHashMap<>();
        for (Componente c : Componente.ordineStandard()) {
            LivelloDanno liv = (overrides != null && overrides.containsKey(c)) ? overrides.get(c) : defaultLivello;
            out.put(c, generaPngComponente(c, liv, seed));
        }
        return out;
    }

    private static Color baseColor(Componente c, int seed) {
        int shift = (seed * 3) % 12;
        return switch (c) {
            case SCHERMO -> new Color(22 + shift, 34, 48);
            case BATTERIA -> new Color(24, 38 + shift, 46);
            case SCHEDA_MADRE -> new Color(20, 42, 38 + shift);
            case SUB_BOARD -> new Color(26 + shift, 36, 46);
            case FLEX -> new Color(28, 34 + shift, 52);
            case PORTA_USB -> new Color(24, 34, 44 + shift);
        };
    }
}
