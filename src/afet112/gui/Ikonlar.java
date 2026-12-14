package afet112.gui;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Harici resim veya font sembolune bagli kalmadan her cozunurlukte keskin gorunen
 * saf Graphics2D vektor ikon fabrikasi.
 */
public final class Ikonlar {

    public enum Tur {
        RADAR, OLAY, EKIP, HASTANE, ISTATISTIK, KULLANICI,
        ARTI, DEPREM, SES_ACIK, SES_KAPALI, YARDIM, CIKIS, KUYRUK, TAKIP,
        BINA, UYDU, TSUNAMI, ORMAN_YANGINI,
        TOPLANMA, SUNUM, KARNE, HAVA,
        KBRN, IHA, ALTYAPI, TELEFON
    }

    private Ikonlar() {
    }

    public static Icon olustur(Tur tur, int boyut, Color renk) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                g2.translate(x, y);
                g2.setColor(renk);
                float kalinlik = Math.max(1.6f, boyut / 10.5f);
                g2.setStroke(new BasicStroke(kalinlik, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                ciz(g2, tur, boyut);
                g2.dispose();
            }

            @Override
            public int getIconWidth() {
                return boyut;
            }

            @Override
            public int getIconHeight() {
                return boyut;
            }
        };
    }

    private static void ciz(Graphics2D g2, Tur tur, int s) {
        double m = s * 0.14;
        double w = s - 2 * m;
        double cx = s / 2.0;
        double cy = s / 2.0;

        switch (tur) {
            case RADAR -> {
                g2.draw(new Ellipse2D.Double(m, m, w, w));
                g2.draw(new Ellipse2D.Double(cx - w * 0.24, cy - w * 0.24, w * 0.48, w * 0.48));
                g2.draw(new Line2D.Double(cx, cy, cx + w * 0.36, cy - w * 0.32));
                g2.fill(new Ellipse2D.Double(cx - 1.8, cy - 1.8, 3.6, 3.6));
            }
            case OLAY -> {
                Path2D ucgen = new Path2D.Double();
                ucgen.moveTo(cx, m + 1);
                ucgen.lineTo(s - m, s - m - 1);
                ucgen.lineTo(m, s - m - 1);
                ucgen.closePath();
                g2.draw(ucgen);
                g2.draw(new Line2D.Double(cx, m + w * 0.36, cx, m + w * 0.64));
                g2.fill(new Ellipse2D.Double(cx - 1.3, m + w * 0.76, 2.6, 2.6));
            }
            case EKIP -> {
                Path2D kalkan = new Path2D.Double();
                kalkan.moveTo(cx, m);
                kalkan.lineTo(s - m - 1, m + w * 0.22);
                kalkan.lineTo(s - m - 1, cy + w * 0.1);
                kalkan.curveTo(s - m - 1, s - m - 1, cx, s - m, cx, s - m);
                kalkan.curveTo(cx, s - m, m + 1, s - m - 1, m + 1, cy + w * 0.1);
                kalkan.lineTo(m + 1, m + w * 0.22);
                kalkan.closePath();
                g2.draw(kalkan);
                g2.draw(new Line2D.Double(cx - w * 0.18, cy, cx - w * 0.04, cy + w * 0.16));
                g2.draw(new Line2D.Double(cx - w * 0.04, cy + w * 0.16, cx + w * 0.22, cy - w * 0.14));
            }
            case HASTANE -> {
                g2.draw(new RoundRectangle2D.Double(m, m, w, w, s * 0.25, s * 0.25));
                g2.draw(new Line2D.Double(cx, m + w * 0.24, cx, s - m - w * 0.24));
                g2.draw(new Line2D.Double(m + w * 0.24, cy, s - m - w * 0.24, cy));
            }
            case ISTATISTIK -> {
                double taban = s - m - 1;
                g2.draw(new Line2D.Double(m, taban, s - m, taban));
                g2.draw(new Line2D.Double(m + w * 0.2, taban, m + w * 0.2, m + w * 0.55));
                g2.draw(new Line2D.Double(cx, taban, cx, m + w * 0.2));
                g2.draw(new Line2D.Double(s - m - w * 0.2, taban, s - m - w * 0.2, m + w * 0.38));
            }
            case KULLANICI -> {
                double r = w * 0.22;
                g2.draw(new Ellipse2D.Double(cx - r, m + 1, r * 2, r * 2));
                g2.draw(new Arc2D.Double(m + 1, cy + 1, w - 2, w * 0.72, 0, 180, Arc2D.OPEN));
            }
            case ARTI -> {
                g2.draw(new Line2D.Double(cx, m + 1, cx, s - m - 1));
                g2.draw(new Line2D.Double(m + 1, cy, s - m - 1, cy));
            }
            case DEPREM -> {
                Path2D dalga = new Path2D.Double();
                dalga.moveTo(m, cy);
                dalga.lineTo(m + w * 0.22, cy);
                dalga.lineTo(m + w * 0.36, m + 1);
                dalga.lineTo(m + w * 0.54, s - m - 1);
                dalga.lineTo(m + w * 0.70, m + w * 0.25);
                dalga.lineTo(m + w * 0.82, cy);
                dalga.lineTo(s - m, cy);
                g2.draw(dalga);
            }
            case SES_ACIK -> {
                Path2D hop = new Path2D.Double();
                hop.moveTo(m, cy - w * 0.16);
                hop.lineTo(m + w * 0.25, cy - w * 0.16);
                hop.lineTo(m + w * 0.52, m + 1);
                hop.lineTo(m + w * 0.52, s - m - 1);
                hop.lineTo(m + w * 0.25, cy + w * 0.16);
                hop.lineTo(m, cy + w * 0.16);
                hop.closePath();
                g2.draw(hop);
                g2.draw(new Arc2D.Double(m + w * 0.48, cy - w * 0.24, w * 0.36, w * 0.48, -50, 100, Arc2D.OPEN));
                g2.draw(new Arc2D.Double(m + w * 0.56, cy - w * 0.38, w * 0.44, w * 0.76, -50, 100, Arc2D.OPEN));
            }
            case SES_KAPALI -> {
                Path2D hop = new Path2D.Double();
                hop.moveTo(m, cy - w * 0.16);
                hop.lineTo(m + w * 0.25, cy - w * 0.16);
                hop.lineTo(m + w * 0.52, m + 1);
                hop.lineTo(m + w * 0.52, s - m - 1);
                hop.lineTo(m + w * 0.25, cy + w * 0.16);
                hop.lineTo(m, cy + w * 0.16);
                hop.closePath();
                g2.draw(hop);
                g2.draw(new Line2D.Double(m + w * 0.68, cy - w * 0.18, s - m, cy + w * 0.18));
                g2.draw(new Line2D.Double(s - m, cy - w * 0.18, m + w * 0.68, cy + w * 0.18));
            }
            case YARDIM -> {
                g2.draw(new Ellipse2D.Double(m, m, w, w));
                g2.draw(new Arc2D.Double(cx - w * 0.15, m + w * 0.22, w * 0.30, w * 0.28, -20, 210, Arc2D.OPEN));
                g2.draw(new Line2D.Double(cx, m + w * 0.48, cx, m + w * 0.60));
                g2.fill(new Ellipse2D.Double(cx - 1.3, m + w * 0.72, 2.6, 2.6));
            }
            case CIKIS -> {
                g2.draw(new Line2D.Double(m + w * 0.45, m + 1, m + 1, m + 1));
                g2.draw(new Line2D.Double(m + 1, m + 1, m + 1, s - m - 1));
                g2.draw(new Line2D.Double(m + 1, s - m - 1, m + w * 0.45, s - m - 1));
                g2.draw(new Line2D.Double(cx - 1, cy, s - m, cy));
                g2.draw(new Line2D.Double(s - m - w * 0.24, cy - w * 0.24, s - m, cy));
                g2.draw(new Line2D.Double(s - m - w * 0.24, cy + w * 0.24, s - m, cy));
            }
            case KUYRUK -> {
                g2.draw(new Ellipse2D.Double(m, m, w, w));
                g2.draw(new Line2D.Double(cx, cy, cx, m + w * 0.25));
                g2.draw(new Line2D.Double(cx, cy, cx + w * 0.26, cy + w * 0.12));
            }
            case TAKIP -> {
                g2.draw(new Line2D.Double(m + 1, s - m - 2, m + w * 0.35, m + w * 0.52));
                g2.draw(new Line2D.Double(m + w * 0.35, m + w * 0.52, m + w * 0.62, m + w * 0.68));
                g2.draw(new Line2D.Double(m + w * 0.62, m + w * 0.68, s - m - 1, m + 2));
                g2.fill(new Ellipse2D.Double(s - m - 3.5, m, 5, 5));
            }
            case BINA -> {
                Path2D cati = new Path2D.Double();
                cati.moveTo(m, cy - w * 0.08);
                cati.lineTo(cx, m);
                cati.lineTo(s - m, cy - w * 0.08);
                g2.draw(cati);
                g2.draw(new RoundRectangle2D.Double(m + w * 0.14, cy - w * 0.06, w * 0.72, w * 0.56, 2, 2));
                g2.draw(new Line2D.Double(cx - w * 0.16, cy + w * 0.12, cx - w * 0.16, cy + w * 0.24));
                g2.draw(new Line2D.Double(cx + w * 0.16, cy + w * 0.12, cx + w * 0.16, cy + w * 0.24));
            }
            case UYDU -> {
                g2.draw(new Ellipse2D.Double(cx - w * 0.28, cy - w * 0.28, w * 0.56, w * 0.56));
                g2.draw(new Arc2D.Double(m, m, w, w, 25, 130, Arc2D.OPEN));
                g2.draw(new Arc2D.Double(m, m, w, w, 205, 130, Arc2D.OPEN));
                g2.fill(new Ellipse2D.Double(cx - 1.6, cy - 1.6, 3.2, 3.2));
            }
            case TSUNAMI -> {
                Path2D dalga1 = new Path2D.Double();
                dalga1.moveTo(m, cy - w * 0.05);
                dalga1.curveTo(m + w * 0.28, m, m + w * 0.42, cy + w * 0.22, m + w * 0.68, cy - w * 0.14);
                dalga1.curveTo(m + w * 0.82, m + w * 0.05, s - m - w * 0.06, cy + w * 0.04, s - m, cy - w * 0.05);
                g2.draw(dalga1);

                Path2D dalga2 = new Path2D.Double();
                dalga2.moveTo(m, cy + w * 0.26);
                dalga2.curveTo(m + w * 0.30, cy - w * 0.02, m + w * 0.52, s - m, s - m, cy + w * 0.22);
                g2.draw(dalga2);
            }
            case ORMAN_YANGINI -> {
                Path2D alev = new Path2D.Double();
                alev.moveTo(cx, m);
                alev.curveTo(s - m, cy - w * 0.12, s - m, s - m, cx, s - m);
                alev.curveTo(m, s - m, m, cy, cx - w * 0.14, cy - w * 0.12);
                alev.curveTo(cx - w * 0.04, cy + w * 0.10, cx, cy - w * 0.12, cx, m);
                g2.draw(alev);
                Path2D icAlev = new Path2D.Double();
                icAlev.moveTo(cx + w * 0.04, cy - w * 0.02);
                icAlev.curveTo(cx + w * 0.20, cy + w * 0.18, cx + w * 0.12, s - m - w * 0.12, cx, s - m - w * 0.10);
                icAlev.curveTo(cx - w * 0.14, s - m - w * 0.12, cx - w * 0.10, cy + w * 0.15, cx + w * 0.04, cy - w * 0.02);
                g2.draw(icAlev);
            }
            case TOPLANMA -> {
                Path2D cadir = new Path2D.Double();
                cadir.moveTo(cx, m + 1);
                cadir.lineTo(s - m, s - m - 1);
                cadir.lineTo(m, s - m - 1);
                cadir.closePath();
                g2.draw(cadir);
                Path2D kapi = new Path2D.Double();
                kapi.moveTo(cx, cy + w * 0.08);
                kapi.lineTo(cx + w * 0.16, s - m - 1);
                kapi.moveTo(cx, cy + w * 0.08);
                kapi.lineTo(cx - w * 0.16, s - m - 1);
                g2.draw(kapi);
            }
            case SUNUM -> {
                Path2D oynat = new Path2D.Double();
                oynat.moveTo(m + w * 0.16, m + 1);
                oynat.lineTo(s - m, cy);
                oynat.lineTo(m + w * 0.16, s - m - 1);
                oynat.closePath();
                g2.draw(oynat);
            }
            case KARNE -> {
                g2.draw(new RoundRectangle2D.Double(m + w * 0.08, m, w * 0.84, w, 3, 3));
                g2.draw(new Line2D.Double(m + w * 0.28, m + w * 0.34, s - m - w * 0.28, m + w * 0.34));
                g2.draw(new Line2D.Double(m + w * 0.28, cy + w * 0.06, s - m - w * 0.34, cy + w * 0.06));
                g2.draw(new Line2D.Double(m + w * 0.28, cy + w * 0.28, cx + w * 0.06, cy + w * 0.28));
            }
            case HAVA -> {
                g2.draw(new Line2D.Double(m, cy - w * 0.18, s - m - w * 0.15, cy - w * 0.18));
                g2.draw(new Arc2D.Double(s - m - w * 0.30, cy - w * 0.38, w * 0.28, w * 0.22, -90, 220, Arc2D.OPEN));
                g2.draw(new Line2D.Double(m + w * 0.10, cy + w * 0.14, s - m, cy + w * 0.14));
                g2.draw(new Line2D.Double(m, cy + w * 0.38, cx + w * 0.22, cy + w * 0.38));
            }
            case KBRN -> {
                g2.draw(new Ellipse2D.Double(cx - w * 0.11, cy - w * 0.11, w * 0.22, w * 0.22));
                g2.draw(new Arc2D.Double(m + 0.5, m + 0.5, w - 1, w - 1, 60, 60, Arc2D.PIE));
                g2.draw(new Arc2D.Double(m + 0.5, m + 0.5, w - 1, w - 1, 180, 60, Arc2D.PIE));
                g2.draw(new Arc2D.Double(m + 0.5, m + 0.5, w - 1, w - 1, 300, 60, Arc2D.PIE));
            }
            case IHA -> {
                g2.draw(new Line2D.Double(m, cy, s - m, cy));
                g2.draw(new Line2D.Double(cx, m + w * 0.12, cx, s - m - w * 0.18));
                g2.draw(new Line2D.Double(cx - w * 0.18, s - m - w * 0.18, cx + w * 0.18, s - m - w * 0.18));
                g2.fill(new Ellipse2D.Double(cx - 2.0, cy - 2.0, 4.0, 4.0));
            }
            case ALTYAPI -> {
                Path2D simsek = new Path2D.Double();
                simsek.moveTo(cx + w * 0.12, m);
                simsek.lineTo(m + w * 0.18, cy + w * 0.04);
                simsek.lineTo(cx + w * 0.04, cy + w * 0.04);
                simsek.lineTo(cx - w * 0.12, s - m);
                simsek.lineTo(s - m - w * 0.18, cy - w * 0.04);
                simsek.lineTo(cx - w * 0.04, cy - w * 0.04);
                simsek.closePath();
                g2.draw(simsek);
            }
            case TELEFON -> {
                g2.draw(new RoundRectangle2D.Double(cx - w * 0.28, m, w * 0.56, w, 3, 3));
                g2.draw(new Line2D.Double(cx - w * 0.10, m + w * 0.14, cx + w * 0.10, m + w * 0.14));
                g2.fill(new Ellipse2D.Double(cx - 1.4, s - m - w * 0.18, 2.8, 2.8));
            }
        }
    }
}
