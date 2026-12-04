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
