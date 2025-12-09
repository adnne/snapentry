package com.api.snapentry.controller;

import com.api.snapentry.entity.Document;
import com.api.snapentry.service.DocumentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Slf4j
@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentService documentService;



    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<String> upload(@RequestPart("file") MultipartFile file) throws IOException {
        Document doc = documentService.upload(file);
        log.info("file name {}",doc.getFileName());
        log.info("extracted data {}",doc.getExtractedText());
        return ResponseEntity.ok("file uploaded")    ;
    }
}
