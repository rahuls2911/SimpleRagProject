package com.learning.RagLearning.controllers;

import com.learning.RagLearning.dto.QueryDto;
import com.learning.RagLearning.dto.ResponseDto;
import com.learning.RagLearning.services.QueryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class QueryController {

    @Autowired
    QueryService queryService;

    @RequestMapping(method = RequestMethod.POST, value = "/query")
    public ResponseEntity<ResponseDto> getAnswer(@RequestBody QueryDto query){

       ResponseDto res =  queryService.query(query.getQuery());
       return new ResponseEntity(res, HttpStatus.OK);



    }



}
