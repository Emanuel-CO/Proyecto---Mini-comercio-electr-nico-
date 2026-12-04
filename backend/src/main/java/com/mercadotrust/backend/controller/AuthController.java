package com.mercadotrust.backend.controller;

import com.mercadotrust.backend.dto.AuthRequest;
import com.mercadotrust.backend.dto.AuthResponse;
import com.mercadotrust.backend.dto.RegisterRequest;
import com.mercadotrust.backend.entity.Usuario;
import com.mercadotrust.backend.exception.RecursoDuplicadoException;
import com.mercadotrust.backend.exception.ResourceNotFoundException;
import com.mercadotrust.backend.repository.UsuarioRepository;
import com.mercadotrust.backend.security.CustomUserDetailsService;
import com.mercadotrust.backend.security.JwtService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Autenticación", description = "Endpoints públicos de registro, login y verificación JWT")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;

    public AuthController(
            AuthenticationManager authenticationManager,
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            CustomUserDetailsService userDetailsService
    ) {
        this.authenticationManager = authenticationManager;
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
    }

    @PostMapping("/register")
    @Operation(summary = "Registrar nuevo cliente en la plataforma")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request) {
        String normalizedEmail = request.getCorreo().trim().toLowerCase();
        if (usuarioRepository.existsByCorreo(normalizedEmail)) {
            throw new RecursoDuplicadoException(
                    "Ya existe un usuario registrado con el correo: " + request.getCorreo()
            );
        }

        Usuario usuario = new Usuario();
        usuario.setNombresCompletos(request.getNombresCompletos().trim());
        usuario.setCorreo(normalizedEmail);
        usuario.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        usuario.setTelefono(request.getTelefono() != null ? request.getTelefono().trim() : "");
        usuario.setDireccionEnvio(request.getDireccionEnvio() != null ? request.getDireccionEnvio().trim() : "");
        usuario.setAceptaPoliticaDatos(request.getAceptaPoliticaDatos() != null ? request.getAceptaPoliticaDatos() : true);

        String rol = (request.getRol() != null && request.getRol().equalsIgnoreCase("ADMIN")) ? "ADMIN" : "CLIENTE";
        usuario.setRol(rol);
        usuario.setEstado("ACTIVO");

        Usuario guardado = usuarioRepository.save(usuario);
        UserDetails userDetails = userDetailsService.loadUserByUsername(guardado.getCorreo());
        String token = jwtService.generateToken(userDetails, guardado.getRol(), guardado.getId());

        return ResponseEntity.status(HttpStatus.CREATED).body(toAuthResponse(token, guardado));
    }

    @PostMapping("/login")
    @Operation(summary = "Iniciar sesión y obtener token JWT")
    public ResponseEntity<?> login(@Valid @RequestBody AuthRequest request) {
        String normalizedEmail = request.getCorreo().trim().toLowerCase();
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.getPassword())
        );

        Usuario usuario = usuarioRepository.findByCorreo(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));

        UserDetails userDetails = userDetailsService.loadUserByUsername(usuario.getCorreo());
        String token = jwtService.generateToken(userDetails, usuario.getRol(), usuario.getId());

        return ResponseEntity.ok(toAuthResponse(token, usuario));
    }

    @GetMapping("/me")
    @Operation(summary = "Obtener datos del usuario autenticado actual")
    public ResponseEntity<?> getMe() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("mensaje", "No autenticado"));
        }

        String correo = auth.getName();
        return usuarioRepository.findByCorreo(correo)
                .map(u -> {
                    Map<String, Object> body = new HashMap<>();
                    body.put("id", u.getId());
                    body.put("nombresCompletos", u.getNombresCompletos());
                    body.put("correo", u.getCorreo());
                    body.put("rol", u.getRol());
                    body.put("telefono", u.getTelefono() != null ? u.getTelefono() : "");
                    body.put("direccionEnvio", u.getDireccionEnvio() != null ? u.getDireccionEnvio() : "");
                    body.put("aceptaPoliticaDatos", u.getAceptaPoliticaDatos());
                    body.put("estado", u.getEstado());
                    body.put("fechaRegistro", u.getCreatedAt());
                    return ResponseEntity.ok(body);
                })
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Solicitar código de recuperación de contraseña (6 dígitos)")
    public ResponseEntity<?> forgotPassword(@RequestBody Map<String, String> payload) {
        String email = payload != null ? payload.get("email") : null;
        if (email == null || email.trim().isEmpty()) {
            throw new IllegalArgumentException("El correo electrónico es obligatorio.");
        }

        String normalizedEmail = email.trim().toLowerCase();
        Usuario usuario = usuarioRepository.findByCorreo(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("No existe una cuenta registrada con ese correo."));

        String code = String.format("%06d", new SecureRandom().nextInt(1_000_000));
        usuario.setResetCode(code);
        usuario.setResetCodeExpiry(LocalDateTime.now().plusMinutes(15));
        usuarioRepository.save(usuario);

        return ResponseEntity.ok(Map.of(
                "mensaje", "Código de recuperación generado con éxito.",
                "demoCode", code
        ));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Restablecer contraseña usando el código de verificación")
    public ResponseEntity<?> resetPassword(@RequestBody Map<String, String> payload) {
        String email = payload != null ? payload.get("email") : null;
        String code = payload != null ? payload.get("code") : null;
        String newPassword = payload != null ? payload.get("newPassword") : null;

        if (email == null || email.trim().isEmpty()) {
            throw new IllegalArgumentException("El correo electrónico es obligatorio.");
        }
        if (code == null || code.trim().isEmpty()) {
            throw new IllegalArgumentException("El código de verificación es obligatorio.");
        }
        if (newPassword == null || newPassword.length() < 8) {
            throw new IllegalArgumentException("La nueva contraseña debe tener al menos 8 caracteres.");
        }

        String normalizedEmail = email.trim().toLowerCase();
        Usuario usuario = usuarioRepository.findByCorreo(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("No existe una cuenta registrada con ese correo."));

        if (usuario.getResetCode() == null || !usuario.getResetCode().equals(code.trim())) {
            throw new IllegalArgumentException("El código de verificación es incorrecto.");
        }
        if (usuario.getResetCodeExpiry() == null || LocalDateTime.now().isAfter(usuario.getResetCodeExpiry())) {
            throw new IllegalArgumentException("El código de verificación ha expirado. Solicita uno nuevo.");
        }

        usuario.setPasswordHash(passwordEncoder.encode(newPassword));
        usuario.setResetCode(null);
        usuario.setResetCodeExpiry(null);
        usuarioRepository.save(usuario);

        return ResponseEntity.ok(Map.of(
                "mensaje", "Tu contraseña ha sido restablecida correctamente. Ya puedes iniciar sesión."
        ));
    }

    private AuthResponse toAuthResponse(String token, Usuario u) {
        return new AuthResponse(
                token,
                u.getId(),
                u.getCorreo(),
                u.getNombresCompletos(),
                u.getRol(),
                u.getTelefono() != null ? u.getTelefono() : "",
                u.getDireccionEnvio() != null ? u.getDireccionEnvio() : "",
                u.getAceptaPoliticaDatos(),
                u.getEstado(),
                u.getCreatedAt()
        );
    }
}
