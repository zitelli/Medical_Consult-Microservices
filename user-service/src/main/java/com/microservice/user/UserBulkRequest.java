package com.microservice.user;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record UserBulkRequest(@NotEmpty @Valid List<UserRequest> users) { }
