package com.microservice.user;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@Transactional
public class UserService {

    private final UserRepository repo;

    public UserService(UserRepository repo) { this.repo = repo; }

    public UserResponse create(UserRequest req) {
        if (repo.existsByEmail(req.email())) {
            throw new DuplicateEmailException(req.email());
        }
        User u = new User();
        u.setName(req.name());
        u.setEmail(req.email());
        u.setRole(req.role());
        return UserResponse.from(repo.save(u));
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        return repo.findAll().stream().map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findByRole(UserRole role) {
        return repo.findByRole(role).stream().map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse findById(Long id) {
        return repo.findById(id).map(UserResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
    }

    public UserResponse update(Long id, UserRequest req) {
        User u = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
        if (!u.getEmail().equals(req.email()) && repo.existsByEmail(req.email())) {
            throw new DuplicateEmailException(req.email());
        }
        u.setName(req.name());
        u.setEmail(req.email());
        u.setRole(req.role());
        return UserResponse.from(repo.save(u));
    }

    public void delete(Long id) {
        if (!repo.existsById(id)) {
            throw new ResourceNotFoundException("User not found: " + id);
        }
        repo.deleteById(id);
    }
}