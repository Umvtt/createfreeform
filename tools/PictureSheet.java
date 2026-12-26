import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

import javax.imageio.ImageIO;

/** Puts all pictures of a folder on one sheet: java tools/PictureSheet.java FOLDER OUT.jpg [print]. "print" also writes it to the log as text. */
public class PictureSheet {
	private static final int COLUMNS = 4;
	private static final int WIDTH = 480;
	private static final int HEIGHT = 270;
	private static final int LABEL = 18;

	public static void main(String[] args) throws Exception {
		System.setProperty("java.awt.headless", "true");
		File[] files = new File(args[0]).listFiles((dir, name) -> name.endsWith(".png"));
		if (files == null || files.length == 0) {
			System.out.println("No pictures in " + args[0]);
			return;
		}
		List<File> pictures = Arrays.stream(files)
			.sorted()
			.toList();
		int rows = (pictures.size() + COLUMNS - 1) / COLUMNS;
		BufferedImage sheet =
			new BufferedImage(COLUMNS * WIDTH, rows * (HEIGHT + LABEL), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = sheet.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
		g.setColor(Color.WHITE);
		for (int i = 0; i < pictures.size(); i++) {
			int x = i % COLUMNS * WIDTH;
			int y = i / COLUMNS * (HEIGHT + LABEL);
			g.drawImage(ImageIO.read(pictures.get(i)), x, y + LABEL, WIDTH, HEIGHT, null);
			g.drawString(pictures.get(i)
				.getName()
				.replace(".png", ""), x + 4, y + 14);
		}
		g.dispose();
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		ImageIO.write(sheet, "jpg", bytes);
		Files.write(Path.of(args[1]), bytes.toByteArray());
		System.out.println(pictures.size() + " pictures on " + args[1]);
		if (args.length > 2)
			for (String line : Base64.getMimeEncoder(4000, new byte[] { '\n' })
				.encodeToString(bytes.toByteArray())
				.split("\n"))
				System.out.println("SHEET " + line);
	}
}
