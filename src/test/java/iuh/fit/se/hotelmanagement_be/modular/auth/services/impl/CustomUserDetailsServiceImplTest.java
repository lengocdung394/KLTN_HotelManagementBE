package iuh.fit.se.hotelmanagement_be.modular.auth.services.impl;

import iuh.fit.se.hotelmanagement_be.modular.auth.entities.Account;
import iuh.fit.se.hotelmanagement_be.modular.auth.entities.Permission;
import iuh.fit.se.hotelmanagement_be.modular.auth.entities.Role;
import iuh.fit.se.hotelmanagement_be.modular.auth.repositories.AccountRepository;
import iuh.fit.se.hotelmanagement_be.modular.auth.repositories.RoleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceImplTest {
    @Mock
    AccountRepository accountRepository;

    @Mock
    RoleRepository roleRepository;

    @InjectMocks
    CustomUserDetailsServiceImpl userDetailsService;

    @Test
    void branchAdminGetsManagerPermissions() {
        Role adminRole = new Role();
        adminRole.setCode("ROLE_ADMIN");
        Account admin = new Account();
        admin.setEmail("admin@example.com");
        admin.setRoles(Set.of(adminRole));

        Permission permission = new Permission();
        permission.setCode("VIEW_BOOKING");
        Role managerRole = new Role();
        managerRole.setCode("ROLE_MANAGER");
        managerRole.setPermissions(new HashSet<>(Set.of(permission)));

        when(accountRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));
        when(roleRepository.findByCode("ROLE_MANAGER")).thenReturn(Optional.of(managerRole));

        Account loadedAdmin = (Account) userDetailsService.loadUserByUsername("admin@example.com");
        List<String> authorities = loadedAdmin.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        assertThat(authorities).contains("VIEW_BOOKING");
    }
}
