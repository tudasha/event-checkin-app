package com.event.backend;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class QrCodeGeneratorTest {

    @Test
    void pngDecodesBackToTheTicketToken() throws Exception {
        String token = UUID.randomUUID().toString();

        byte[] png = QrCodeGenerator.png(token, 250);
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));

        assertEquals(250, image.getWidth());
        int[] pixels = image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
        RGBLuminanceSource source = new RGBLuminanceSource(image.getWidth(), image.getHeight(), pixels);
        String decoded = new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(source))).getText();

        assertEquals(token, decoded);
    }
}
