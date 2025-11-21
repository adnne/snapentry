package com.api.snapentry.service;

import com.api.snapentry.entity.Document;
import com.api.snapentry.repository.DocumentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class DocumentService {

    private final DocumentRepository documentRepository;

    private final String uploadDir = "C:/snapentry-uploads/";

    public Document upload(MultipartFile file) throws IOException {

        File dir = new File(uploadDir);
        if (!dir.exists()) dir.mkdirs();

        String filePath = uploadDir + file.getOriginalFilename();

        File saveFile = new File(filePath);
        file.transferTo(saveFile);

        Document doc = Document.builder()
                .fileName(file.getOriginalFilename())
                .fileType(file.getContentType())
                .fileSize(file.getSize())
                .storagePath(filePath)
                .uploadedAt(LocalDateTime.now())
                .build();

        return documentRepository.save(doc);
    }
}
