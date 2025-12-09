package com.api.snapentry.service;

import com.api.snapentry.config.DocumentAIConfig;
import com.api.snapentry.entity.Document;
import com.api.snapentry.repository.DocumentRepository;
import com.google.cloud.documentai.v1.DocumentProcessorServiceClient;

import com.google.cloud.documentai.v1.ProcessRequest;
import com.google.cloud.documentai.v1.ProcessResponse;
import com.google.cloud.documentai.v1.RawDocument;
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

@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final DocumentAIConfig documentAIConfig;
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

        try (DocumentProcessorServiceClient client = DocumentProcessorServiceClient.create()) {

            // Read the file into memory
            byte[] imageFileData = Files.readAllBytes(imageFile.toPath());
            ByteString content = ByteString.copyFrom(imageFileData);

            // Configure the request
            String name = String.format("projects/%s/locations/%s/processors/%s",
                    documentAIConfig.getProjectId(),
                    documentAIConfig.getLocation(),
                    documentAIConfig.getProcessorId());

            // Determine MIME type
            String mimeType = determineMimeType(imageFile.getName());

            RawDocument document = RawDocument.newBuilder()
                    .setContent(content)
                    .setMimeType(mimeType)
                    .build();

            ProcessRequest request = ProcessRequest.newBuilder()
                    .setName(name)
                    .setRawDocument(document)
                    .build();

            // Process the document
            ProcessResponse response = client.processDocument(request);
            com.google.cloud.documentai.v1.Document docResponse = response.getDocument();

            String extractedText = docResponse.getText();
            log.info("Extracted text length: {}", extractedText.length());

            return extractedText;

        } catch (Exception e) {
            log.error("Error extracting text from image: {}", e.getMessage(), e);
            throw new IOException("Failed to extract text from image", e);
        }
    }

    private String extractTextFromPdf(File pdfFile) throws IOException {
        StringBuilder extractedText = new StringBuilder();

        try (PDDocument document = PDDocument.load(pdfFile)) {
            PDFRenderer pdfRenderer = new PDFRenderer(document);

            // Process each page
            for (int page = 0; page < document.getNumberOfPages(); page++) {
                BufferedImage bufferedImage = pdfRenderer.renderImageWithDPI(page, 300);

                // Save temporarily as image
                File tempImage = File.createTempFile("pdf_page_" + page, ".png");
                ImageIO.write(bufferedImage, "PNG", tempImage);

                // Extract text from the image
                String pageText = extractTextFromImage(tempImage);
                extractedText.append(pageText).append("\n\n");

                // Clean up temp file
                tempImage.delete();
            }

            log.info("Extracted text from {} pages", document.getNumberOfPages());

        } catch (Exception e) {
            log.error("Error extracting text from PDF: {}", e.getMessage(), e);
            throw new IOException("Failed to extract text from PDF", e);
        }

        return extractedText.toString();
    }

    private String determineMimeType(String fileName) {
        String lowerCase = fileName.toLowerCase();
        if (lowerCase.endsWith(".pdf")) return "application/pdf";
        if (lowerCase.endsWith(".png")) return "image/png";
        if (lowerCase.endsWith(".jpg") || lowerCase.endsWith(".jpeg")) return "image/jpeg";
        if (lowerCase.endsWith(".tiff") || lowerCase.endsWith(".tif")) return "image/tiff";
        if (lowerCase.endsWith(".gif")) return "image/gif";
        if (lowerCase.endsWith(".bmp")) return "image/bmp";
        return "application/octet-stream";
    }
}