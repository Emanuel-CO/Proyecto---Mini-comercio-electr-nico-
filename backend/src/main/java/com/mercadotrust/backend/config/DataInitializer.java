package com.mercadotrust.backend.config;

import com.mercadotrust.backend.entity.Usuario;
import com.mercadotrust.backend.repository.UsuarioRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DataInitializer {

    @Bean
    public CommandLineRunner initDemoUsers(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder
    ) {
        return args -> {
            if (!usuarioRepository.existsByCorreo("admin@mercadotrust.co")) {
                Usuario admin = new Usuario();
                admin.setRol("ADMIN");
                admin.setNombresCompletos("Administrador Mercado Trust");
                admin.setCorreo("admin@mercadotrust.co");
                admin.setPasswordHash(passwordEncoder.encode("Admin1234!"));
                admin.setTelefono("3104829910");
                admin.setDireccionEnvio("Carrera 5 # 12-40 Centro, Neiva, Huila");
                admin.setAceptaPoliticaDatos(true);
                admin.setEstado("ACTIVO");
                usuarioRepository.save(admin);
            }

            if (!usuarioRepository.existsByCorreo("camila.rojas@correo.co")) {
                Usuario cliente = new Usuario();
                cliente.setRol("CLIENTE");
                cliente.setNombresCompletos("Camila Rojas Trujillo");
                cliente.setCorreo("camila.rojas@correo.co");
                cliente.setPasswordHash(passwordEncoder.encode("Cliente1234!"));
                cliente.setTelefono("3157423319");
                cliente.setDireccionEnvio("Calle 18 # 32-14 Barrio Altico, Neiva, Huila");
                cliente.setAceptaPoliticaDatos(true);
                cliente.setEstado("ACTIVO");
                usuarioRepository.save(cliente);
            }
        };
    }
}
