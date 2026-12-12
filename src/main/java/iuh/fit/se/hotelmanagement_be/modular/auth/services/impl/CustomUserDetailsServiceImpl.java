package iuh.fit.se.hotelmanagement_be.modular.auth.services.impl;

import iuh.fit.se.hotelmanagement_be.modular.auth.entities.Account;
import iuh.fit.se.hotelmanagement_be.modular.auth.repositories.AccountRepository;
import iuh.fit.se.hotelmanagement_be.modular.auth.repositories.RoleRepository;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.stream.Collectors;

@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Service
public class CustomUserDetailsServiceImpl implements UserDetailsService {

    AccountRepository accountRepository;
    RoleRepository roleRepository;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        Account account = accountRepository.findByEmail(username)
                .orElseThrow(() -> new UsernameNotFoundException("Account not found with email: " + username));
        boolean isBranchAdmin = account.getRoles() != null && account.getRoles().stream()
                .anyMatch(role -> "ROLE_ADMIN".equals(role.getCode()));
        if (isBranchAdmin) {
            Set<String> managerPermissionCodes = roleRepository.findByCode("ROLE_MANAGER")
                    .orElseThrow(() -> new IllegalStateException("ROLE_MANAGER is not configured"))
                    .getPermissions()
                    .stream()
                    .map(permission -> permission.getCode())
                    .collect(Collectors.toSet());
            account.setInheritedPermissionCodes(managerPermissionCodes);
        }
        return account;
    }


}
