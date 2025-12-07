import com.formdev.flatlaf.FlatDarkLaf;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Single-file Steganography app with FlatLaf dark theme.
 * - Uses LSB on R,G,B channels (preserves alpha)
 * - Adds delimiter (one null byte) to mark end of message
 * - Checks capacity and prevents overflow
 */
public class SteganographyApp extends JFrame {

    private BufferedImage loadedImage = null;
    private BufferedImage encodedImage = null;
    private JLabel imageLabel;
    private JTextArea messageArea;

    public SteganographyApp() {
        setTitle("Digital Steganography - Dark UI");
        setSize(1000, 650);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout(12, 12));

        // Left panel - controls
        JPanel left = new JPanel(new BorderLayout(10, 10));
        left.setPreferredSize(new Dimension(340, 0));
        left.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        JLabel title = new JLabel("Steganography (LSB)");
        title.setFont(new Font("Segoe UI", Font.BOLD, 18));
        left.add(title, BorderLayout.NORTH);

        JPanel buttons = new JPanel(new GridLayout(4, 1, 10, 10));
        JButton btnOpen = new JButton("📁 Open Image");
        JButton btnEncode = new JButton("🔐 Encode Message");
        JButton btnSave = new JButton("💾 Save Encoded Image");
        JButton btnDecode = new JButton("🔍 Decode Message");
        buttons.add(btnOpen);
        buttons.add(btnEncode);
        buttons.add(btnSave);
        buttons.add(btnDecode);

        left.add(buttons, BorderLayout.CENTER);

        messageArea = new JTextArea(6, 20);
        messageArea.setLineWrap(true);
        messageArea.setWrapStyleWord(true);
        messageArea.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        messageArea.setBorder(BorderFactory.createTitledBorder("Secret message"));

        left.add(new JScrollPane(messageArea), BorderLayout.SOUTH);

        // Center panel - image preview
        imageLabel = new JLabel("No Image Loaded", SwingConstants.CENTER);
        imageLabel.setFont(new Font("Segoe UI", Font.PLAIN, 16));
        imageLabel.setOpaque(true);
        imageLabel.setBackground(new Color(0x2b2b2b));
        imageLabel.setForeground(Color.LIGHT_GRAY);
        imageLabel.setBorder(BorderFactory.createLineBorder(Color.DARK_GRAY));

        add(left, BorderLayout.WEST);
        add(new JScrollPane(imageLabel), BorderLayout.CENTER);

        // actions
        btnOpen.addActionListener(e -> openImage());
        btnEncode.addActionListener(e -> encodeAction());
        btnSave.addActionListener(e -> saveAction());
        btnDecode.addActionListener(e -> decodeAction());
    }

    // ---------- UI Actions ----------
    private void openImage() {
        JFileChooser chooser = new JFileChooser();
        int ret = chooser.showOpenDialog(this);
        if (ret != JFileChooser.APPROVE_OPTION) return;

        try {
            File f = chooser.getSelectedFile();
            BufferedImage img = ImageIO.read(f);
            if (img == null) {
                JOptionPane.showMessageDialog(this, "Selected file is not a supported image.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            loadedImage = img;
            encodedImage = null; // clear previous encoded image
            showPreview(loadedImage);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Failed to open image:\n" + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void encodeAction() {
        if (loadedImage == null) {
            JOptionPane.showMessageDialog(this, "Please open an image first.", "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String message = messageArea.getText();
        if (message == null || message.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Enter a message to encode.", "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        try {
            BufferedImage out = StegUtil.encodeMessage(loadedImage, message);
            encodedImage = out;
            showPreview(encodedImage);
            JOptionPane.showMessageDialog(this, "Message encoded successfully!", "Success", JOptionPane.INFORMATION_MESSAGE);
        } catch (IllegalArgumentException ia) {
            JOptionPane.showMessageDialog(this, ia.getMessage(), "Capacity Error", JOptionPane.ERROR_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Encoding failed:\n" + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void saveAction() {
        BufferedImage toSave = (encodedImage != null) ? encodedImage : loadedImage;
        if (toSave == null) {
            JOptionPane.showMessageDialog(this, "No image to save.", "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JFileChooser chooser = new JFileChooser();
        int ret = chooser.showSaveDialog(this);
        if (ret != JFileChooser.APPROVE_OPTION) return;
        try {
            File out = chooser.getSelectedFile();
            // ensure .png extension
            String path = out.getAbsolutePath();
            if (!path.toLowerCase().endsWith(".png")) out = new File(path + ".png");
            ImageIO.write(toSave, "png", out);
            JOptionPane.showMessageDialog(this, "Saved: " + out.getName(), "Saved", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Save failed:\n" + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void decodeAction() {
        BufferedImage img = (encodedImage != null) ? encodedImage : loadedImage;
        if (img == null) {
            JOptionPane.showMessageDialog(this, "No image loaded/encoded.", "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        try {
            String msg = StegUtil.decodeMessage(img);
            if (msg.isEmpty()) msg = "<no hidden message found>";
            JOptionPane.showMessageDialog(this, "Decoded message:\n" + msg, "Decoded", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Decoding failed:\n" + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void showPreview(BufferedImage img) {
        if (img == null) {
            imageLabel.setIcon(null);
            imageLabel.setText("No Image Loaded");
            return;
        }
        // scale preview to fit center area
        int maxW = Math.max(400, getWidth() - 380);
        int maxH = getHeight() - 80;
        Image scaled = img.getScaledInstance(maxW, maxH, Image.SCALE_SMOOTH);
        imageLabel.setIcon(new ImageIcon(scaled));
        imageLabel.setText(null);
    }

    // ---------- Utilities ----------
    private static class StegUtil {

        // Convert message to binary + delimiter (single null byte)
        private static String toBinaryWithDelimiter(String message) {
            StringBuilder sb = new StringBuilder();
            for (char c : message.toCharArray()) {
                sb.append(String.format("%8s", Integer.toBinaryString(c)).replace(' ', '0'));
            }
            sb.append("00000000"); // delimiter: one null char
            return sb.toString();
        }

        // Encode using LSBs of R, G, B channels sequentially
        static BufferedImage encodeMessage(BufferedImage src, String message) {
            String bits = toBinaryWithDelimiter(message);
            int totalBits = bits.length();
            int width = src.getWidth();
            int height = src.getHeight();
            int capacity = width * height * 3; // 3 bits per pixel (R,G,B)

            if (totalBits > capacity) {
                throw new IllegalArgumentException("Message too long for this image. Capacity (bits): " + capacity + ", Required: " + totalBits);
            }

            // Create copy preserving alpha
            BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);

            int bitIndex = 0;

            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int pixel = src.getRGB(x, y);

                    int a = (pixel >> 24) & 0xFF;
                    int r = (pixel >> 16) & 0xFF;
                    int g = (pixel >> 8) & 0xFF;
                    int b = pixel & 0xFF;

                    // modify R LSB
                    if (bitIndex < totalBits) {
                        int bit = bits.charAt(bitIndex) - '0';
                        r = (r & 0xFE) | bit;
                        bitIndex++;
                    }
                    // modify G LSB
                    if (bitIndex < totalBits) {
                        int bit = bits.charAt(bitIndex) - '0';
                        g = (g & 0xFE) | bit;
                        bitIndex++;
                    }
                    // modify B LSB
                    if (bitIndex < totalBits) {
                        int bit = bits.charAt(bitIndex) - '0';
                        b = (b & 0xFE) | bit;
                        bitIndex++;
                    }

                    int newPixel = (a << 24) | (r << 16) | (g << 8) | b;
                    out.setRGB(x, y, newPixel);
                }
            }
            return out;
        }

        // Decode by reading R,G,B LSBs sequentially until delimiter found
        static String decodeMessage(BufferedImage img) {
            int width = img.getWidth();
            int height = img.getHeight();

            StringBuilder bitBuilder = new StringBuilder();

            outer:
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int pixel = img.getRGB(x, y);
                    int r = (pixel >> 16) & 0xFF;
                    int g = (pixel >> 8) & 0xFF;
                    int b = pixel & 0xFF;

                    bitBuilder.append(r & 1);
                    bitBuilder.append(g & 1);
                    bitBuilder.append(b & 1);

                    // optional small optimization: check for delimiter each byte
                    int len = bitBuilder.length();
                    if (len >= 8) {
                        // check last bytes in groups when we have multiple of 8
                        if (len % 8 == 0) {
                            // check last byte if it's null
                            String lastByte = bitBuilder.substring(len - 8, len);
                            if (lastByte.equals("00000000")) {
                                break outer;
                            }
                        }
                    }
                }
            }

            // convert bits to chars until delimiter
            StringBuilder msg = new StringBuilder();
            for (int i = 0; i + 8 <= bitBuilder.length(); i += 8) {
                String byteStr = bitBuilder.substring(i, i + 8);
                int val = Integer.parseInt(byteStr, 2);
                if (val == 0) break;
                msg.append((char) val);
            }
            return msg.toString();
        }
    }

    // ---------- Main ----------
    public static void main(String[] args) {
        // Ensure the FlatLaf jar is on the classpath
        try {
            FlatDarkLaf.setup(); // dark theme
        } catch (Exception e) {
            System.out.println("FlatLaf setup failed: " + e.getMessage());
        }

        SwingUtilities.invokeLater(() -> {
            SteganographyApp app = new SteganographyApp();
            app.setVisible(true);
        });
    }
}
