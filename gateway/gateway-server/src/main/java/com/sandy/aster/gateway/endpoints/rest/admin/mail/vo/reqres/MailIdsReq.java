package com.sandy.aster.gateway.endpoints.rest.admin.mail.vo.reqres;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record MailIdsReq( @NotEmpty @Size( max = 200 ) List<Long> ids ) {}
