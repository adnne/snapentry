package com.api.snapentry.service;

import com.api.snapentry.entity.Document;
import com.api.snapentry.repository.DocumentRepository;
import com.google.cloud.vision.v1.*;
import com.google.protobuf.ByteString;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final String uploadDir = "C:/snapentry-uploads/";

    public Document upload(MultipartFile file) throws IOException {
        File dir = new File(uploadDir);
        if (!dir.exists()) dir.mkdirs();

        String filePath = uploadDir + file.getOriginalFilename();
        File saveFile = new File(filePath);
        file.transferTo(saveFile);

        String extractedText = extractText(saveFile, file.getContentType());

        Document doc = Document.builder()
                .fileName(file.getOriginalFilename())
                .fileType(file.getContentType())
                .fileSize(file.getSize())
                .storagePath(filePath)
                .extractedText(extractedText)
                .uploadedAt(LocalDateTime.now())
                .build();

        return documentRepository.save(doc);
    }

    private String extractText(File file, String contentType) throws IOException {
        if (contentType != null && contentType.equals("application/pdf")) {
            return extractTextFromPdf(file);
        } else if (contentType != null && contentType.startsWith("image/")) {
            return extractTextFromImage(file);
        }
        return "";
    }

    private String extractTextFromImage(File imageFile) throws IOException {
        try (ImageAnnotatorClient vision = ImageAnnotatorClient.create()) {
            // Read image file
            byte[] data = Files.readAllBytes(imageFile.toPath());
            ByteString imgBytes = ByteString.copyFrom(data);

            // Build image
            Image img = Image.newBuilder().setContent(imgBytes).build();
            Feature feat = Feature.newBuilder().setType(Feature.Type.DOCUMENT_TEXT_DETECTION).build();
            AnnotateImageRequest request = AnnotateImageRequest.newBuilder()
                    .addFeatures(feat)
                    .setImage(img)
                    .build();

            // Perform OCR
            BatchAnnotateImagesResponse response = vision.batchAnnotateImages(List.of(request));
            List<AnnotateImageResponse> responses = response.getResponsesList();

            StringBuilder extractedText = new StringBuilder();
            for (AnnotateImageResponse res : responses) {
                if (res.hasError()) {
                    log.error("Error during OCR: " + res.getError().getMessage());
                    return "";
                }

                // Extract full text
                TextAnnotation annotation = res.getFullTextAnnotation();
                extractedText.append(annotation.getText());
            }

            return extractedText.toString();
        } catch (Exception e) {
            log.error("Error extracting text from image: " + e.getMessage(), e);
            throw new IOException("Failed to extract text from image", e);
        }
    }

    // TODO validate tha maximum number of pages
    private String extractTextFromPdf(File pdfFile) throws IOException {
        StringBuilder extractedText = new StringBuilder();

        try (PDDocument document = PDDocument.load(pdfFile)) {
            PDFRenderer pdfRenderer = new PDFRenderer(document);

            // Convert each page to image and perform OCR
            for (int pageNum = 0; pageNum < document.getNumberOfPages(); pageNum++) {
                BufferedImage image = pdfRenderer.renderImageWithDPI(pageNum, 300); // 300 DPI for better quality

                // Save temp image
                File tempImageFile = File.createTempFile("page_" + pageNum, ".png");
                ImageIO.write(image, "png", tempImageFile);

                // Extract text from image
                String pageText = extractTextFromImage(tempImageFile);
                extractedText.append(pageText).append("\n\n");

                // Delete temp file
                tempImageFile.delete();
            }
        } catch (Exception e) {
            log.error("Error extracting text from PDF: " + e.getMessage(), e);
            throw new IOException("Failed to extract text from PDF", e);
        }

        return extractedText.toString();
    }
}