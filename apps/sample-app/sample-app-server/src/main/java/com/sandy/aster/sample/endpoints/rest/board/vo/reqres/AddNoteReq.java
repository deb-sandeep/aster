package com.sandy.aster.sample.endpoints.rest.board.vo.reqres;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddNoteReq( @NotBlank @Size( max = 512 ) String text ) {}
