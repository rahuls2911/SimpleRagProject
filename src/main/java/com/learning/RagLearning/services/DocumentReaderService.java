package com.learning.RagLearning.services;

import jakarta.annotation.PostConstruct;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ai.document.Document;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;


@Service
public class DocumentReaderService {

    @Value("classpath*:docs/*.pdf")
    Resource[] resources;


    @Value("${app.init-data:false}")
    private boolean initData;

    @Autowired
    VectorStore vectorStore;

    @PostConstruct
    public void loadConfiguration(){

        if(!initData) {
            System.out.println("Not my first time");

            return;
        }

        System.out.println("It is first time");


        List<Document> docs = new ArrayList<>();

        TokenTextSplitter textSplitter = TokenTextSplitter.builder()
                .withChunkSize(1000)
                .build();

        for (Resource resource : resources) {

            PagePdfDocumentReader reader =
                    new PagePdfDocumentReader(
                            resource,
                            PdfDocumentReaderConfig.builder()
                                    .withPagesPerDocument(1)
                                    .build()
                    );
            List<Document> pages = reader.read();
            List<Document> chunks = textSplitter.apply(pages);
            docs.addAll(chunks);
        }

        vectorStore.add(docs);



    }

}