import java.io.ByteArrayOutputStream;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import java.util.Base64;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;

/** Writes the pictures of a folder into the job log as text: java art/PrintPictures.java FOLDER */
public class PrintPictures {
	public static void main(String[] args) throws Exception {
		System.setProperty("java.awt.headless", "true");
		File[] files = new File(args[0]).listFiles((dir, name) -> name.endsWith(".png"));
		if (files == null || files.length == 0)
			throw new IllegalStateException("No pictures");
		Arrays.sort(files);
		for (File file : files) {
			BufferedImage png = ImageIO.read(file);
			BufferedImage rgb = new BufferedImage(png.getWidth(), png.getHeight(), BufferedImage.TYPE_INT_RGB);
			rgb.createGraphics().drawImage(png, 0, 0, null);
			ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
			ImageWriteParam quality = writer.getDefaultWriteParam();
			quality.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
			quality.setCompressionQuality(.93f);
			writer.setOutput(ImageIO.createImageOutputStream(bytes));
			writer.write(null, new IIOImage(rgb, null, null), quality);
			((java.io.Closeable) writer.getOutput()).close();
			for (String line : Base64.getMimeEncoder(4000, new byte[] { '\n' }).encodeToString(bytes.toByteArray()).split("\n"))
				System.out.println("PIC " + file.getName() + " " + line);
		}
	}
}
