package io.github.marg4ryn.strata.user.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import io.github.marg4ryn.strata.user.model.User;
import io.github.marg4ryn.strata.user.repository.UserRepository;
import io.github.marg4ryn.strata.common.exception.ObjectNotFoundException;

@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository userRepository;

    public User loadUserEntityByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ObjectNotFoundException("User not found with email: " + email));
    }

    public User loadUserEntityById(String id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ObjectNotFoundException("User not found with id: " + id));
    }

    public User updateUser(User user) {
        return userRepository.save(user);
    }
}
