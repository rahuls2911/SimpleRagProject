package com.learning.RagLearning.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;


@Data
public class ResponseDto {


    public ResponseDto(String response){
        this.response = response;
    }

    @JsonProperty("response")
    String response;
}
