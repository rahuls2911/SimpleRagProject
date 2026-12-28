package com.learning.RagLearning.services;


import com.learning.RagLearning.dto.ResponseDto;
import lombok.AllArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@AllArgsConstructor(onConstructor_ = @Autowired)
public class QueryService {

    private ChatClient chatClient;
    private DocumentReaderService documentReaderService;
    private VectorStore vectorStore;

    public ResponseDto query(String question) {




        String systemPrompt = """
                You are an HR chatbot.
                Answer using only the provided context.
                
                 IMPORTANT:
                 - Write responses in properly formatted English.
                 - Always maintain spaces between words.
                 - Use paragraphs and bullet points where appropriate.
                 - Never concatenate words.
                - If the answer is unavailable in the context,
                  say you don't have that information.   
      
        """;

        StringBuilder sb = new StringBuilder();


        List<Document> relevantDocs = vectorStore.similaritySearch(SearchRequest.builder().query(question)
                .topK(4)
                .build());
        sb.append(("context:{"));
        for(Document doc:relevantDocs){
            sb.append(doc.getText());
            sb.append(",");

        }
        sb.append("}");
        sb.append("\nQuestion:-");
        sb.append(question);


        String response =  chatClient.prompt(systemPrompt)
                .user(sb.toString())
                .call()
                .content();

        return new ResponseDto(response);
    }








}
