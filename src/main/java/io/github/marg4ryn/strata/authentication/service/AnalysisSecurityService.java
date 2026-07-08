package io.github.marg4ryn.strata.authentication.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import io.github.marg4ryn.strata.repositoryanalysis.model.AnalysisInfo;
import io.github.marg4ryn.strata.repositoryanalysis.repository.AnalysisInfoRepository;
import io.github.marg4ryn.strata.user.model.User;
import io.github.marg4ryn.strata.user.service.UserService;

@Service("analysisSecurity")
@RequiredArgsConstructor
public class AnalysisSecurityService {

    private final AnalysisInfoRepository analysisInfoRepository;
    private final UserService userService;

    public boolean canRead(Authentication authentication, String analysisId) {
        AnalysisInfo analysis = analysisInfoRepository.findById(analysisId).orElse(null);
        if (analysis == null) {
            return true;
        }

        if (analysis.isPublic()) {
            return true;
        }

        if (authentication == null || !authentication.isAuthenticated() ||
                authentication instanceof AnonymousAuthenticationToken) {
            return false;
        }

        String email = authentication.getName();
        User user = userService.loadUserEntityByEmail(email);

        if (user.getRole() == User.Role.ADMIN) {
            return true;
        }

        return analysis.isOwnedByUser(user);
    }
}
