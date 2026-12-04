import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Random;

/**
 * Génère les textures des modèles de la Mort et du Recouvreur.
 * Les positions (u, v) et tailles des cubes doivent rester identiques à celles de DeathModel et CollectorModel.
 *
 * Utilisation : java extras/tools/SursisTextures.java src/main/resources/assets/sursis/textures/entity src/main/resources/assets/sursis/textures/item
 */
public class SursisTextures {
    private static final int CLEAR = 0x00000000;

    interface FacePainter {
        /** face : 0 dessus, 1 dessous, 2 droite, 3 avant, 4 gauche, 5 arrière. */
        void paint(Canvas c, int x0, int y0, int w, int h, int face);
    }

    static final class Canvas {
        final BufferedImage img;
        final Random random;

        Canvas(int w, int h, long seed) {
            img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            random = new Random(seed);
        }

        void set(int x, int y, int argb) {
            if (x >= 0 && y >= 0 && x < img.getWidth() && y < img.getHeight()) img.setRGB(x, y, argb);
        }

        void fill(int x0, int y0, int w, int h, int argb) {
            for (int x = x0; x < x0 + w; x++) for (int y = y0; y < y0 + h; y++) set(x, y, argb);
        }

        /** Remplissage avec un léger bruit autour d'une couleur. */
        void noisy(int x0, int y0, int w, int h, int rgb, int amount) {
            for (int x = x0; x < x0 + w; x++) {
                for (int y = y0; y < y0 + h; y++) set(x, y, shade(rgb, random.nextInt(amount * 2 + 1) - amount));
            }
        }

        /** Peint les six faces d'un cube placé en (u, v), au format UV de Minecraft. */
        void box(int u, int v, int w, int h, int d, FacePainter painter) {
            painter.paint(this, u + d, v, w, d, 0);
            painter.paint(this, u + d + w, v, w, d, 1);
            painter.paint(this, u, v + d, d, h, 2);
            painter.paint(this, u + d, v + d, w, h, 3);
            painter.paint(this, u + d + w, v + d, d, h, 4);
            painter.paint(this, u + d + w + d, v + d, w, h, 5);
        }

        void save(File file) throws IOException {
            ImageIO.write(img, "png", file);
        }
    }

    static int shade(int rgb, int delta) {
        int r = clamp(((rgb >> 16) & 0xFF) + delta);
        int g = clamp(((rgb >> 8) & 0xFF) + delta);
        int b = clamp((rgb & 0xFF) + delta);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    // ---------------------------------------------------------------- Matières

    /** Tissu de robe : bruit sombre et plis verticaux. */
    static FacePainter cloth(int rgb) {
        return (c, x0, y0, w, h, face) -> {
            c.noisy(x0, y0, w, h, rgb, 5);
            if (face >= 2) {
                for (int x = x0 + 1; x < x0 + w; x += 3) {
                    for (int y = y0; y < y0 + h; y++) c.set(x, y, shade(rgb, -10 - c.random.nextInt(4)));
                }
            }
        };
    }

    /** Tissu dont le bas est effiloché (pixels transparents irréguliers). */
    static FacePainter tattered(int rgb) {
        return (c, x0, y0, w, h, face) -> {
            cloth(rgb).paint(c, x0, y0, w, h, face);
            if (face < 2) return;
            for (int x = x0; x < x0 + w; x++) {
                int cut = c.random.nextInt(Math.max(1, h / 2 + 1));
                for (int y = y0 + h - cut; y < y0 + h; y++) c.set(x, y, CLEAR);
            }
        };
    }

    static FacePainter bone() {
        return (c, x0, y0, w, h, face) -> {
            c.noisy(x0, y0, w, h, 0xD9D2BA, 6);
            if (face == 1) c.noisy(x0, y0, w, h, 0xB3AB92, 4);
        };
    }

    static FacePainter solid(int rgb, int noise) {
        return (c, x0, y0, w, h, face) -> c.noisy(x0, y0, w, h, rgb, noise);
    }

    static FacePainter wood() {
        return (c, x0, y0, w, h, face) -> {
            c.noisy(x0, y0, w, h, 0x3B2A1E, 4);
            for (int y = y0; y < y0 + h; y += 5) c.set(x0, y, 0xFF2A1D14);
        };
    }

    /** Lame d'acier : dégradé avec un fil brillant sur le dessous (le tranchant). */
    static FacePainter steel() {
        return (c, x0, y0, w, h, face) -> {
            for (int y = y0; y < y0 + h; y++) {
                for (int x = x0; x < x0 + w; x++) {
                    int base = (y == y0 + h - 1 && face >= 2) || face == 1 ? 0xE4EAF0 : 0x8E97A1;
                    c.set(x, y, shade(base, c.random.nextInt(9) - 4));
                }
            }
        };
    }

    static FacePainter iron() {
        return (c, x0, y0, w, h, face) -> {
            c.noisy(x0, y0, w, h, 0x5C6168, 6);
            // Rivets aux coins.
            if (w >= 4 && h >= 3) {
                c.set(x0 + 1, y0 + 1, 0xFF9AA0A8);
                c.set(x0 + w - 2, y0 + 1, 0xFF9AA0A8);
            }
        };
    }

    static FacePainter chain() {
        return (c, x0, y0, w, h, face) -> {
            for (int y = y0; y < y0 + h; y++) {
                for (int x = x0; x < x0 + w; x++) {
                    boolean link = (y - y0) % 2 == 0;
                    c.set(x, y, link ? 0xFF7D838C : 0xFF3E434A);
                }
            }
        };
    }

    // ---------------------------------------------------------------- La Mort (128 x 128)

    static final int ROBE = 0x1C1A22;
    static final int ROBE_DARK = 0x111016;

    static void death(File dir) throws IOException {
        Canvas c = new Canvas(128, 128, 1313);
        Canvas eyes = new Canvas(128, 128, 1);

        c.box(0, 0, 10, 12, 6, cloth(ROBE));                    // torse
        c.box(32, 0, 14, 4, 8, cloth(0x24212C));                // mantelet
        c.box(0, 18, 12, 6, 8, cloth(ROBE));                    // robe haute
        c.box(40, 18, 14, 4, 10, tattered(ROBE));               // robe basse
        c.box(0, 32, 14, 5, 0, tattered(ROBE_DARK));            // lambeaux avant
        c.box(28, 32, 14, 5, 0, tattered(ROBE_DARK));           // lambeaux arrière

        // Le crâne, avec son visage sur la face avant.
        c.box(0, 40, 6, 7, 6, bone());
        int fx = 6, fy = 46; // face avant du crâne : 6 x 7
        for (int y : new int[]{2, 3}) {
            c.set(fx + 1, fy + y, 0xFF0A0A0C);
            c.set(fx + 4, fy + y, 0xFF0A0A0C);
        }
        c.set(fx + 2, fy + 2, 0xFF5E5848);
        c.set(fx + 3, fy + 2, 0xFF5E5848);
        c.set(fx + 2, fy + 4, 0xFF1A1816);
        c.set(fx + 3, fy + 4, 0xFF1A1816);
        for (int x = 1; x <= 4; x++) {
            c.set(fx + x, fy + 5, x % 2 == 0 ? 0xFFEDE7D3 : 0xFF3A362E);
            c.set(fx + x, fy + 6, 0xFF2A2620);
        }
        // Les yeux qui brillent (couche lumineuse).
        eyes.set(fx + 1, fy + 3, 0xFF7FF6FF);
        eyes.set(fx + 4, fy + 3, 0xFF7FF6FF);
        eyes.set(fx + 1, fy + 2, 0x8048C8DC);
        eyes.set(fx + 4, fy + 2, 0x8048C8DC);

        // La capuche : l'intérieur (faces tournées vers le crâne) est presque noir.
        c.box(24, 40, 8, 2, 10, cloth(0x201D27));
        c.box(60, 40, 1, 8, 10, cloth(0x201D27));
        c.box(82, 40, 1, 8, 10, cloth(0x201D27));
        c.box(104, 40, 6, 8, 1, cloth(0x201D27));
        c.fill(24 + 10 + 8, 40, 8, 10, 0xFF07060A);              // dessous du haut de capuche

        // Bras : manches, avant-bras et mains en os.
        c.box(0, 60, 4, 9, 4, tattered(ROBE));
        c.box(16, 60, 2, 6, 2, bone());
        c.box(24, 60, 2, 2, 3, bone());
        c.box(34, 60, 4, 9, 4, tattered(ROBE));
        c.box(50, 60, 2, 6, 2, bone());
        c.box(58, 60, 2, 2, 3, bone());

        // La faux.
        c.box(0, 76, 1, 34, 1, wood());
        c.box(8, 76, 1, 2, 8, steel());
        c.box(26, 76, 1, 2, 5, steel());
        c.box(38, 76, 1, 2, 3, steel());

        // La cordelière.
        c.box(48, 76, 12, 1, 8, solid(0x6B5A3A, 8));

        c.save(new File(dir, "death.png"));
        eyes.save(new File(dir, "death_eyes.png"));

        // Dernière phase du combat : les mêmes yeux, mais rouges.
        Canvas fury = new Canvas(128, 128, 3);
        fury.set(fx + 1, fy + 3, 0xFFFF4A3A);
        fury.set(fx + 4, fy + 3, 0xFFFF4A3A);
        fury.set(fx + 1, fy + 2, 0x80C82020);
        fury.set(fx + 4, fy + 2, 0x80C82020);
        fury.save(new File(dir, "death_eyes_fury.png"));
    }

    // ---------------------------------------------------------------- Le Recouvreur (128 x 64)

    static void collector(File dir) throws IOException {
        Canvas c = new Canvas(128, 64, 4242);
        Canvas glow = new Canvas(128, 64, 2);
        int coat = 0x2B2D33;

        // Torse : manteau de cuir, sangle en travers, boutons.
        c.box(0, 0, 12, 12, 8, cloth(coat));
        int tx = 8, ty = 8; // face avant du torse : 12 x 12
        for (int i = 0; i < 12; i++) c.set(tx + i, ty + i, 0xFF4A3424);
        for (int y = 2; y < 11; y += 3) c.set(tx + 6, ty + y, 0xFFB08D3C);

        c.box(40, 0, 14, 2, 10, solid(0x4A3424, 6));              // ceinturon
        c.fill(40 + 10 + 6, 10, 2, 2, 0xFFC9A74A);                 // boucle
        c.box(88, 0, 12, 5, 8, tattered(coat));                    // pans du manteau

        // Casque : visière en T, yeux violets derrière la fente.
        c.box(0, 20, 8, 9, 8, iron());
        int hx = 8, hy = 28; // face avant du casque : 8 x 9
        for (int x = 1; x <= 6; x++) c.set(hx + x, hy + 3, 0xFF050507);
        for (int y = 4; y <= 6; y++) c.set(hx + 3, hy + y, 0xFF050507);
        for (int y = 4; y <= 6; y++) c.set(hx + 4, hy + y, 0xFF050507);
        c.set(hx + 2, hy + 3, 0xFFB57EDC);
        c.set(hx + 5, hy + 3, 0xFFB57EDC);
        glow.set(hx + 2, hy + 3, 0xFFD9A8FF);
        glow.set(hx + 5, hy + 3, 0xFFD9A8FF);
        c.box(32, 20, 2, 2, 8, solid(0x3B1F4A, 6));                // crête

        c.box(52, 20, 6, 4, 6, iron());                            // épaulières
        c.box(76, 20, 6, 4, 6, iron());

        c.box(0, 37, 4, 12, 4, cloth(coat));                       // bras
        c.box(16, 37, 4, 12, 4, cloth(coat));
        c.box(32, 37, 6, 2, 6, iron());                            // menottes
        c.box(56, 37, 6, 2, 6, iron());

        FacePainter leg = (cv, x0, y0, w, h, face) -> {
            cv.noisy(x0, y0, w, h, 0x24252A, 5);
            if (face >= 2) cv.noisy(x0, y0 + h - 4, w, 4, 0x1A1410, 4); // bottes
        };
        c.box(80, 37, 4, 12, 4, leg);
        c.box(96, 37, 4, 12, 4, leg);

        c.box(112, 37, 1, 8, 1, chain());                          // chaînes
        c.box(116, 37, 1, 8, 1, chain());
        c.box(120, 37, 1, 7, 1, chain());

        // La lanterne d'âmes : cadre noir, vitres lumineuses.
        c.box(104, 20, 1, 2, 1, solid(0x1E1E22, 3));
        FacePainter lantern = (cv, x0, y0, w, h, face) -> {
            cv.fill(x0, y0, w, h, 0xFF1E1E22);
            if (face >= 2) {
                cv.fill(x0 + 1, y0 + 1, w - 2, h - 2, 0xFF4FD6E0);
                glow.fill(x0 + 1, y0 + 1, w - 2, h - 2, 0xFF8FF4FF);
            }
        };
        c.box(108, 20, 4, 5, 4, lantern);
        c.box(32, 53, 4, 1, 4, solid(0x1E1E22, 3));

        c.save(new File(dir, "collector.png"));
        glow.save(new File(dir, "collector_glow.png"));
    }

    // ---------------------------------------------------------------- L'huissier (64 x 64)

    static void bailiff(File dir) throws IOException {
        Canvas c = new Canvas(64, 64, 5150);
        Canvas eyes = new Canvas(64, 64, 4);
        int coat = 0x1B1C22;

        // Visage : crâne gris pâle, lunettes rondes dorées, bouche pincée.
        c.box(0, 0, 6, 7, 6, solid(0xC9CCD1, 5));
        int fx = 6, fy = 6; // face avant : 6 x 7
        for (int x : new int[]{1, 4}) {
            c.set(fx + x, fy + 3, 0xFF0B0B10);
            c.set(fx + x - 1, fy + 3, 0xFFB89A44);
            c.set(fx + x + 1, fy + 3, 0xFFB89A44);
            c.set(fx + x, fy + 2, 0xFFB89A44);
            c.set(fx + x, fy + 4, 0xFFB89A44);
            eyes.set(fx + x, fy + 3, 0xFFC08CFF);
        }
        for (int x = 2; x <= 3; x++) c.set(fx + x, fy + 6, 0xFF4A4A52);

        // Chapeau haut-de-forme : noir, ruban violet à la base de la calotte.
        c.box(24, 0, 10, 1, 10, solid(0x141418, 3));
        FacePainter crown = (cv, x0, y0, w, h, face) -> {
            cv.noisy(x0, y0, w, h, 0x141418, 3);
            if (face >= 2) cv.fill(x0, y0 + h - 2, w, 2, 0xFF5A2D7A);
        };
        c.box(0, 13, 6, 7, 6, crown);

        // Redingote : plastron blanc, écharpe officielle violette, boutons d'argent.
        c.box(24, 13, 8, 10, 4, cloth(coat));
        int tx = 28, ty = 17; // face avant : 8 x 10
        for (int y = 0; y < 4; y++) {
            for (int x = 3 - y / 2; x <= 4 + y / 2; x++) c.set(tx + x, ty + y, 0xFFE8E4DA);
        }
        c.set(tx + 3, ty + 1, 0xFF141418);
        c.set(tx + 4, ty + 1, 0xFF141418);
        for (int i = 0; i < 8; i++) c.set(tx + i, ty + 2 + i, 0xFF7A3FA3);
        for (int y = 5; y < 10; y += 2) c.set(tx + 1, ty + y, 0xFFB9BEC6);

        // Manches noires, poignet blanc, main pâle.
        FacePainter sleeve = (cv, x0, y0, w, h, face) -> {
            cloth(coat).paint(cv, x0, y0, w, h, face);
            if (face >= 2) {
                cv.fill(x0, y0 + h - 3, w, 1, 0xFFE8E4DA);
                cv.noisy(x0, y0 + h - 2, w, 2, 0xC9CCD1, 4);
            }
            if (face == 1) cv.noisy(x0, y0, w, h, 0xC9CCD1, 4);
        };
        c.box(0, 27, 3, 11, 3, sleeve);
        c.box(12, 27, 3, 11, 3, sleeve);

        FacePainter trousers = (cv, x0, y0, w, h, face) -> {
            cv.noisy(x0, y0, w, h, 0x2A2B31, 4);
            for (int y = y0; y < y0 + h; y += 3) if (face >= 2) cv.set(x0 + w / 2, y, 0xFF33343B); // rayures
            if (face >= 2) cv.noisy(x0, y0 + h - 2, w, 2, 0x0C0C0E, 2);
            if (face == 1) cv.noisy(x0, y0, w, h, 0x0C0C0E, 2);
        };
        c.box(24, 27, 3, 11, 3, trousers);
        c.box(36, 27, 3, 11, 3, trousers);

        c.box(0, 41, 8, 6, 5, cloth(coat));                       // bas de la redingote
        c.fill(5 + 3, 46, 2, 6, 0xFF0F1014);                       // fente du devant
        c.box(26, 41, 8, 9, 0, cloth(0x17181D));                   // basques

        // Le registre : couverture violette, coins dorés, tranche crème.
        FacePainter ledger = (cv, x0, y0, w, h, face) -> {
            boolean cover = face == 3 || face == 5;
            cv.noisy(x0, y0, w, h, cover ? 0x3B1F4A : 0xE6DCC0, cover ? 5 : 3);
            if (cover && w >= 3 && h >= 3) {
                cv.set(x0, y0, 0xFFC9A74A);
                cv.set(x0 + w - 1, y0, 0xFFC9A74A);
                cv.set(x0, y0 + h - 1, 0xFFC9A74A);
                cv.set(x0 + w - 1, y0 + h - 1, 0xFFC9A74A);
            }
        };
        c.box(42, 41, 4, 5, 1, ledger);
        c.box(52, 41, 1, 2, 1, wood());
        FacePainter stamp = (cv, x0, y0, w, h, face) -> cv.noisy(x0, y0, w, h, face == 1 ? 0x6A2C8C : 0x2A2A30, 3);
        c.box(52, 44, 2, 1, 2, stamp);

        c.save(new File(dir, "bailiff.png"));
        eyes.save(new File(dir, "bailiff_eyes.png"));
    }

    // ---------------------------------------------------------------- Le Greffier (64 x 64)

    static void clerk(File dir) throws IOException {
        Canvas c = new Canvas(64, 64, 8080);

        // Crâne chauve, nez, dents, orbites creuses.
        c.box(0, 0, 7, 7, 7, bone());
        int fx = 7, fy = 7; // face avant : 7 x 7
        for (int x : new int[]{1, 2, 4, 5}) c.set(fx + x, fy + 2, 0xFF141210);
        c.set(fx + 3, fy + 4, 0xFF2A2620);
        for (int x = 1; x <= 5; x++) c.set(fx + x, fy + 5, x % 2 == 0 ? 0xFF3A362E : 0xFFEDE7D3);
        for (int x = 1; x <= 5; x++) c.set(fx + x, fy + 6, 0xFF8F8770);

        // Visière de comptable et son bandeau : vert bouteille.
        c.box(0, 14, 8, 1, 8, solid(0x2F6B45, 6));
        c.box(28, 0, 8, 1, 4, solid(0x3E8A58, 6));

        // Lunettes : monture fine, verres transparents.
        int gx = 0, gy = 52; // plan avant : 7 x 2
        for (int x = 0; x < 7; x++) c.set(gx + x, gy, (x == 3) ? 0xFF9C8A5A : 0x00000000);
        for (int x : new int[]{0, 2, 4, 6}) {
            c.set(gx + x, gy, 0xFF9C8A5A);
            c.set(gx + x, gy + 1, 0xFF9C8A5A);
        }
        c.set(gx + 1, gy, 0xFF9C8A5A);
        c.set(gx + 5, gy, 0xFF9C8A5A);
        c.set(gx + 1, gy + 1, 0x00000000);
        c.set(gx + 5, gy + 1, 0x00000000);

        // Chemise blanche, gilet gris boutonné, cravate noire.
        FacePainter torso = (cv, x0, y0, w, h, face) -> {
            cv.noisy(x0, y0, w, h, 0xE6E1D3, 4);
            if (face == 3) {
                cv.noisy(x0, y0 + 2, 2, h - 2, 0x4B4F58, 4);
                cv.noisy(x0 + w - 2, y0 + 2, 2, h - 2, 0x4B4F58, 4);
                cv.noisy(x0, y0 + 5, w, h - 5, 0x4B4F58, 4);
                cv.fill(x0 + 3, y0, 2, 5, 0xFF141418);
                for (int y = 6; y < h; y += 2) cv.set(x0 + 4, y0 + y, 0xFFB08D3C);
            } else if (face >= 2) {
                cv.noisy(x0, y0, w, h, 0x4B4F58, 4);
            }
        };
        c.box(0, 23, 8, 10, 5, torso);

        // Bras : manches de chemise, mains en os ; manchettes de lustrine noire.
        FacePainter arm = (cv, x0, y0, w, h, face) -> {
            cv.noisy(x0, y0, w, h, 0xE6E1D3, 4);
            if (face >= 2) cv.noisy(x0, y0 + h - 2, w, 2, 0xD9D2BA, 5);
            if (face == 1) cv.noisy(x0, y0, w, h, 0xD9D2BA, 5);
        };
        c.box(26, 23, 3, 10, 3, arm);
        c.box(38, 23, 3, 10, 3, arm);
        c.box(0, 38, 4, 4, 4, cloth(0x1E1E22));
        c.box(16, 38, 4, 4, 4, cloth(0x1E1E22));

        FacePainter leg = (cv, x0, y0, w, h, face) -> {
            cv.noisy(x0, y0, w, h, 0x3A3C44, 4);
            if (face >= 2) cv.noisy(x0, y0 + h - 2, w, 2, 0x1A1410, 3);
        };
        c.box(32, 38, 3, 11, 3, leg);
        c.box(44, 38, 3, 11, 3, leg);

        // La plume : barbes blanches, tuyau sombre.
        FacePainter quill = (cv, x0, y0, w, h, face) -> {
            for (int y = y0; y < y0 + h; y++) {
                for (int x = x0; x < x0 + w; x++) {
                    int dy = y - y0;
                    boolean shaft = x == x0 + w / 2;
                    boolean vane = dy < h - 1 && Math.abs(x - (x0 + w / 2)) <= Math.min(1, dy);
                    cv.set(x, y, shaft ? 0xFF5A4A3A : vane ? shade(0xF0EEE8, cv.random.nextInt(9) - 4) : 0x00000000);
                }
            }
        };
        c.box(52, 0, 0, 6, 3, quill);
        c.box(52, 9, 1, 2, 1, wood());
        FacePainter stamp = (cv, x0, y0, w, h, face) -> cv.noisy(x0, y0, w, h, face == 1 ? 0x6A2C8C : 0x2A2A30, 3);
        c.box(52, 12, 2, 1, 2, stamp);

        c.save(new File(dir, "clerk.png"));
    }

    // ---------------------------------------------------------------- L'âme fugitive (64 x 64, translucide)

    /** Brume spectrale : bleu pâle, de plus en plus transparente vers le bas. */
    static FacePainter mist(int alphaTop, int alphaBottom) {
        return (c, x0, y0, w, h, face) -> {
            for (int y = y0; y < y0 + h; y++) {
                float k = h <= 1 ? 0f : (y - y0) / (float) (h - 1);
                int alpha = Math.round(alphaTop + (alphaBottom - alphaTop) * (face >= 2 ? k : 0f));
                for (int x = x0; x < x0 + w; x++) {
                    int rgb = shade(0x9FE3EC, c.random.nextInt(17) - 8) & 0xFFFFFF;
                    c.set(x, y, (Math.max(0, Math.min(255, alpha + c.random.nextInt(21) - 10)) << 24) | rgb);
                }
            }
        };
    }

    static void fugitiveSoul(File dir) throws IOException {
        Canvas c = new Canvas(64, 64, 6006);
        Canvas eyes = new Canvas(64, 64, 5);

        // Tête : yeux creux et bouche ouverte, comme un cri.
        c.box(0, 0, 6, 6, 6, mist(0xC8, 0xC8));
        int fx = 6, fy = 6; // face avant : 6 x 6
        for (int x : new int[]{1, 4}) {
            c.set(fx + x, fy + 2, 0xE0102830);
            eyes.set(fx + x, fy + 2, 0xFFE8FFFF);
        }
        c.set(fx + 2, fy + 4, 0xE0102830);
        c.set(fx + 3, fy + 4, 0xE0102830);
        c.set(fx + 2, fy + 5, 0xC0102830);
        c.set(fx + 3, fy + 5, 0xC0102830);

        c.box(0, 16, 7, 8, 4, mist(0xB4, 0xA0));                  // torse
        c.box(24, 0, 6, 5, 4, mist(0xA0, 0x78));                  // queue, segment 1
        c.box(24, 9, 4, 5, 3, mist(0x78, 0x50));                  // segment 2
        c.box(44, 0, 2, 5, 2, mist(0x50, 0x18));                  // segment 3
        c.box(0, 28, 2, 8, 2, mist(0xB4, 0x96));                  // bras
        c.box(8, 28, 2, 8, 2, mist(0xB4, 0x96));
        c.box(16, 28, 3, 1, 3, iron());                            // menotte
        c.box(28, 28, 1, 3, 1, chain());                           // chaîne brisée

        c.save(new File(dir, "fugitive_soul.png"));
        eyes.save(new File(dir, "fugitive_soul_eyes.png"));
    }

    // ---------------------------------------------------------------- La convocation (objet, 16 x 16)

    static void convocation(File dir) throws IOException {
        Canvas c = new Canvas(16, 16, 77);
        // Un pli de parchemin, légèrement de biais, fermé par un sceau de cire violette.
        for (int y = 2; y <= 13; y++) {
            for (int x = 2; x <= 13; x++) {
                boolean edge = x == 2 || x == 13 || y == 2 || y == 13;
                c.set(x, y, edge ? 0xFF8C7A55 : shade(0xE8DDBE, c.random.nextInt(11) - 5));
            }
        }
        for (int x = 4; x <= 11; x++) {
            c.set(x, 5, 0xFF6E6250);
            c.set(x, 7, 0xFF6E6250);
        }
        for (int x = 4; x <= 8; x++) c.set(x, 9, 0xFF6E6250);
        int[][] seal = {{10, 10}, {11, 10}, {9, 11}, {10, 11}, {11, 11}, {12, 11}, {9, 12}, {10, 12}, {11, 12}, {12, 12}, {10, 13}, {11, 13}};
        for (int[] p : seal) c.set(p[0], p[1], 0xFF6A2C8C);
        c.set(10, 11, 0xFFB57EDC);
        c.set(11, 12, 0xFF3E1652);
        c.save(new File(dir, "convocation.png"));
    }

    public static void main(String[] args) throws IOException {
        File dir = new File(args.length > 0 ? args[0] : ".");
        dir.mkdirs();
        death(dir);
        collector(dir);
        bailiff(dir);
        clerk(dir);
        fugitiveSoul(dir);
        if (args.length > 1) convocation(new File(args[1]));
        System.out.println("Textures écrites dans " + dir.getAbsolutePath());
    }
}
