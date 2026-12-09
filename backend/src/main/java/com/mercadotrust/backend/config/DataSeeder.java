package com.mercadotrust.backend.config;

import com.mercadotrust.backend.entity.Categoria;
import com.mercadotrust.backend.entity.Producto;
import com.mercadotrust.backend.entity.Usuario;
import com.mercadotrust.backend.repository.CategoriaRepository;
import com.mercadotrust.backend.repository.ProductoRepository;
import com.mercadotrust.backend.repository.UsuarioRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Component
public class DataSeeder implements CommandLineRunner {

    private final UsuarioRepository usuarioRepository;
    private final CategoriaRepository categoriaRepository;
    private final ProductoRepository productoRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(
            UsuarioRepository usuarioRepository,
            CategoriaRepository categoriaRepository,
            ProductoRepository productoRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.usuarioRepository = usuarioRepository;
        this.categoriaRepository = categoriaRepository;
        this.productoRepository = productoRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        seedAdminUser();
        seedCatalog();
    }

    private void seedAdminUser() {
        boolean hasAdmin = usuarioRepository.findAll().stream()
                .anyMatch(u -> "ADMIN".equalsIgnoreCase(u.getRol()));

        if (!hasAdmin && !usuarioRepository.existsByCorreo("admin@mercadotrust.com")) {
            Usuario admin = new Usuario();
            admin.setRol("ADMIN");
            admin.setNombresCompletos("Administrador Mercado Trust");
            admin.setCorreo("admin@mercadotrust.com");
            admin.setPasswordHash(passwordEncoder.encode("Admin123*"));
            admin.setTelefono("3104829910");
            admin.setDireccionEnvio("Carrera 5 # 12-40 Centro, Neiva, Huila");
            admin.setAceptaPoliticaDatos(true);
            admin.setEstado("ACTIVO");
            usuarioRepository.save(admin);
        }
    }

    private void seedCatalog() {
        Categoria cafe = getOrCreateCategory("Café y Despensa", "Café de origen especial del Huila y productos artesanales seleccionados.");
        Categoria tech = getOrCreateCategory("Tecnología", "Audio inalámbrico, iluminación de escritorio y accesorios funcionales.");
        Categoria cuero = getOrCreateCategory("Marroquinería", "Piezas en cuero legítimo colombiano y mochilas tejidas a mano.");
        Categoria hogar = getOrCreateCategory("Hogar y Diseño", "Termos térmicos, lámparas arquitectónicas y artículos cotidianos.");
        Categoria cuidado = getOrCreateCategory("Cuidado Personal", "Fórmulas botánicas y bienestar diario sin parabenos.");

        List<Producto> semillas = List.of(
                buildProduct(cafe, "CAF-HUI-250", "Café Especial Origen Huila 250g",
                        "Grano Arábica lavado cultivado a 1.750 msnm en Pitalito, Huila. Notas a panela, chocolate oscuro y cítricos balanceados.",
                        "38000", 24,
                        "https://images.unsplash.com/photo-1559056199-641a0ac8b55e?auto=format&fit=crop&w=600&q=80"),
                buildProduct(tech, "TEC-AUD-001", "Audífonos Studio ANC Slate",
                        "Cancelación activa de ruido híbrida, 40 horas de batería continua, carga rápida USB-C y almohadillas en cuero sintético suave.",
                        "289000", 15,
                        "https://images.unsplash.com/photo-1505740420928-5e560c06d30e?auto=format&fit=crop&w=600&q=80"),
                buildProduct(cuero, "MAR-BIL-012", "Billetera Cuero Legítimo Coñac",
                        "Cosida a mano en cuero plena flor colombiano con protección RFID integrada, 6 ranuras para tarjetas y compartimento doble.",
                        "115000", 18,
                        "https://images.unsplash.com/photo-1627123424574-724758594e93?auto=format&fit=crop&w=600&q=80"),
                buildProduct(hogar, "HOG-TER-750", "Termo Acero Térmico Esmeralda 750ml",
                        "Doble pared en acero inoxidable 18/8 libre de BPA. Mantiene bebidas frías por 24 horas y calientes por 12 horas.",
                        "68000", 30,
                        "https://images.unsplash.com/photo-1602143407151-7111542de6e8?auto=format&fit=crop&w=600&q=80"),
                buildProduct(hogar, "HOG-LAM-004", "Lámpara Arquitectónica Roble & Aluminio",
                        "Brazo articulado en aluminio cepillado con base sólida en roble natural. Tres temperaturas de color regulables con control táctil.",
                        "195000", 14,
                        "https://images.unsplash.com/photo-1507473885765-e6ed057f782c?auto=format&fit=crop&w=600&q=80"),
                buildProduct(cuidado, "CUI-KIT-002", "Kit Hidratación Botánica Facial",
                        "Sérum concentrado con vitamina C y ácido hialurónico en frasco ámbar de 30ml acompañado de crema hidratante de caléndula 50ml.",
                        "124000", 22,
                        "https://images.unsplash.com/photo-1620916566398-39f1143ab7be?auto=format&fit=crop&w=600&q=80"),
                buildProduct(cuero, "MAR-MOC-008", "Mochila Tote Tejido Artesanal",
                        "Tejido geométrico de alta resistencia en algodón natural y fibras teñidas con asas en cuero curtido vegetal y bolsillo interno.",
                        "158000", 16,
                        "https://images.unsplash.com/photo-1590874103328-eac38a683ce7?auto=format&fit=crop&w=600&q=80"),
                buildProduct(tech, "TEC-TEC-009", "Teclado Mecánico Compacto Inalámbrico",
                        "Switches táctiles silenciosos, retroiluminación cálida ajustable y conexión multipunto Bluetooth 5.1 / USB-C.",
                        "245000", 12,
                        "https://images.unsplash.com/photo-1618384887929-16ec33fab9ef?auto=format&fit=crop&w=600&q=80"),
                buildProduct(cafe, "CAF-PAN-500", "Miel Orgánica de Bosque Altoandino 500g",
                        "Miel pura multifloral cosechada de forma sostenible en el sur del Huila, sin aditivos ni procesos térmicos.",
                        "32000", 28,
                        "https://images.unsplash.com/photo-1587049352851-8d4e89133924?auto=format&fit=crop&w=600&q=80")
        );

        List<Producto> existentes = productoRepository.findAll();
        for (Producto semilla : semillas) {
            Optional<Producto> match = existentes.stream()
                    .filter(p -> p.getNombre() != null && p.getNombre().equalsIgnoreCase(semilla.getNombre()))
                    .findFirst();

            if (match.isPresent()) {
                Producto existente = match.get();
                existente.setImagenUrl(semilla.getImagenUrl());
                existente.setDescripcion(semilla.getDescripcion());
                productoRepository.save(existente);
            } else {
                productoRepository.save(semilla);
            }
        }
    }

    private Categoria getOrCreateCategory(String nombre, String descripcion) {
        return categoriaRepository.findAll().stream()
                .filter(c -> c.getNombre().equalsIgnoreCase(nombre))
                .findFirst()
                .orElseGet(() -> {
                    Categoria cat = new Categoria();
                    cat.setNombre(nombre);
                    cat.setDescripcion(descripcion);
                    cat.setEstado("ACTIVA");
                    return categoriaRepository.save(cat);
                });
    }

    private Producto buildProduct(
            Categoria categoria,
            String sku,
            String nombre,
            String descripcion,
            String precioCop,
            int stock,
            String imagenUrl
    ) {
        Producto p = new Producto();
        p.setCategoria(categoria);
        p.setSku(sku);
        p.setNombre(nombre);
        p.setDescripcion(descripcion);
        p.setPrecio(new BigDecimal(precioCop));
        p.setStock(stock);
        p.setImagenUrl(imagenUrl);
        p.setEstado("ACTIVO");
        return p;
    }
}
