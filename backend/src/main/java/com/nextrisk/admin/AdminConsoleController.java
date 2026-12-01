package com.nextrisk.admin;

import com.nextrisk.admin.AdminDtos.AdminOverview;
import com.nextrisk.admin.AdminDtos.AdminUser;
import com.nextrisk.admin.AdminDtos.ModuleAccess;
import com.nextrisk.admin.AdminDtos.ModuleAccessUpdate;
import com.nextrisk.admin.AdminDtos.MyModules;
import com.nextrisk.admin.AdminDtos.UpdateUserRequest;
import com.nextrisk.admin.AdminDtos.UserDetail;
import com.nextrisk.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Admin Console")
@SecurityRequirement(name = "bearerAuth")
public class AdminConsoleController {

    private final AdminConsoleService service;

    public AdminConsoleController(AdminConsoleService service) {
        this.service = service;
    }

    @GetMapping("/api/admin/overview")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Admin dashboard", description = "Users, roles, growth and the newest accounts. days = 7, 30 or 90.")
    public AdminOverview overview(@RequestParam(defaultValue = "30") int days) {
        return service.overview(days);
    }

    @GetMapping("/api/admin/console/users")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "All users with profile fields and last activity")
    public List<AdminUser> users() {
        return service.listUsers();
    }

    @GetMapping(value = "/api/admin/console/users/export", produces = "text/csv")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Export users as CSV")
    public ResponseEntity<byte[]> export() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"truvia-users-" + LocalDate.now(ZoneOffset.UTC) + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(("﻿" + service.exportCsv()).getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/api/admin/console/users/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "User details", description = "Profile, active sessions with device and working hours.")
    @ApiResponse(responseCode = "404", description = "Not found")
    public UserDetail detail(@PathVariable long id) {
        return service.detail(id);
    }

    @PutMapping("/api/admin/console/users/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update a user's profile and role", description = "A role change signs the user out.")
    public AdminUser update(@AuthenticationPrincipal Jwt jwt, @PathVariable long id, @Valid @RequestBody UpdateUserRequest req) {
        return service.update(jwt.getSubject(), id, req);
    }

    @DeleteMapping("/api/admin/console/users/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Delete a user", description = "Administrators cannot delete their own account.")
    @ApiResponse(responseCode = "204", description = "Deleted")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        service.delete(jwt.getSubject(), id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/api/admin/console/users/{id}/sessions/{sessionId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Sign out one session of a user")
    public ResponseEntity<Void> revokeSession(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
            @PathVariable String sessionId) {
        service.revokeSession(jwt.getSubject(), id, sessionId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/admin/roles")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Role directory", description = "Responsibilities and standard module access per role.")
    public List<RoleCatalog.RoleDefinition> roles() {
        return RoleCatalog.all();
    }

    @GetMapping("/api/admin/console/users/{id}/modules")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Sidebar module visibility for a user")
    public ModuleAccess modules(@PathVariable long id) {
        return service.moduleAccess(id);
    }

    @PutMapping("/api/admin/console/users/{id}/modules")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Override sidebar module visibility for a user")
    public ModuleAccess updateModules(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
            @Valid @RequestBody ModuleAccessUpdate req) {
        return service.updateModuleAccess(jwt.getSubject(), id, req.modules());
    }

    @GetMapping("/api/me/modules")
    @Operation(summary = "Modules hidden from my sidebar by an administrator")
    public MyModules myModules(@AuthenticationPrincipal Jwt jwt) {
        return service.myModules(AuthService.userIdFrom(jwt.getSubject()));
    }
}
