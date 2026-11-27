package com.microservice.consult;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import com.microservice.consult.dto.UserDTO;
import com.microservice.consult.exception.InvalidUserRoleException;
import com.microservice.consult.exception.ResourceNotFoundException;
import com.microservice.consult.exception.UserServiceUnavailableException;

@Component
public class UserClient {

    private final RestClient client;

    public UserClient(RestClient userRestClient) { this.client = userRestClient; }

    public UserDTO getUser(Long id) {
        try {
            UserDTO user = client.get()
                    .uri("/api/users/{id}", id)
                    .retrieve()
                    .body(UserDTO.class);
            if (user == null) {
                throw new ResourceNotFoundException("User not found: " + id);
            }
            return user;
        } catch (org.springframework.web.client.HttpClientErrorException.NotFound e) {
            throw new ResourceNotFoundException("User not found: " + id);
        } catch (org.springframework.web.client.RestClientException e) {
            throw new UserServiceUnavailableException(e.getMessage());
        }
    }

    public UserDTO requireRole(Long id, String expectedRole) {
        UserDTO u = getUser(id);
        if (!expectedRole.equals(u.role())) {
            throw new InvalidUserRoleException(
                    "User " + id + " has role " + u.role() + ", expected " + expectedRole);
        }
        return u;
    }
}
