package com.example.jonas_project.auth.service;

import com.example.jonas_project.common.exception.DadosInvalidosException;
import com.example.jonas_project.usuario.entity.PerfilUsuario;
import com.example.jonas_project.usuario.entity.Usuario;
import com.example.jonas_project.usuario.repository.UsuarioRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.regex.Pattern;

import static com.example.jonas_project.common.exception.ValidacaoDominio.texto;

@Service
public class AutenticacaoService {
    public static final Duration VALIDADE_TOKEN = Duration.ofHours(1);
    private static final int TAMANHO_MINIMO_SENHA = 8;
    // limite do bcrypt: acima disso o encode lança exceção
    private static final int MAXIMO_BYTES_SENHA = 72;
    private static final int TAMANHO_MAXIMO_CAMPO = 255;
    private static final Pattern FORMATO_EMAIL = Pattern.compile("[^\\s@]+@[^\\s@.]+(?:\\.[^\\s@.]+)+");

    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;

    public AutenticacaoService(UsuarioRepository usuarios, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder) {
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
    }

    /** Cadastro público: sempre cria conta de perfil CLIENTE, sem vínculo com um Cliente. */
    @Transactional
    public Usuario cadastrar(String nome, String email, String senha) {
        return criarConta(nome, email, senha, PerfilUsuario.CLIENTE);
    }

    /** Cadastro interno: o controller restringe ao ADMINISTRADOR. */
    @Transactional
    public Usuario cadastrarFuncionario(String nome, String email, String senha) {
        return criarConta(nome, email, senha, PerfilUsuario.FUNCIONARIO);
    }

    /** Nome e e-mail passam pelas mesmas regras do cadastro; o controller restringe ao ADMINISTRADOR. */
    @Transactional
    public Usuario atualizarFuncionario(Long id, String nome, String email) {
        Usuario funcionario = usuarios.buscarFuncionario(id);
        String nomeValidado = texto(nome, "o nome do usuário", TAMANHO_MAXIMO_CAMPO);
        String emailValidado = validarEmail(email);
        if (!emailValidado.equals(funcionario.getEmail()) && usuarios.existsByEmail(emailValidado)) {
            throw emailJaCadastrado();
        }
        funcionario.alterarDados(nomeValidado, emailValidado);
        return salvarComEmailUnico(funcionario);
    }

    @Transactional(readOnly = true)
    public Usuario buscarAtivo(Long id) {
        return usuarios.buscarAtivo(id);
    }

    private Usuario criarConta(String nome, String email, String senha, PerfilUsuario perfil) {
        if (senha == null || senha.length() < TAMANHO_MINIMO_SENHA || senha.getBytes(StandardCharsets.UTF_8).length > MAXIMO_BYTES_SENHA) {
            throw new DadosInvalidosException("A senha deve ter entre " + TAMANHO_MINIMO_SENHA + " e " + MAXIMO_BYTES_SENHA + " caracteres (acentos contam em dobro).");
        }
        String nomeValidado = texto(nome, "o nome do usuário", TAMANHO_MAXIMO_CAMPO);
        String emailValidado = validarEmail(email);
        if (usuarios.existsByEmail(emailValidado)) {
            throw emailJaCadastrado();
        }
        return salvarComEmailUnico(new Usuario(nomeValidado, emailValidado, passwordEncoder.encode(senha), perfil));
    }

    private static String validarEmail(String email) {
        String emailValidado = texto(normalizarEmail(email), "o e-mail", TAMANHO_MAXIMO_CAMPO);
        if (!FORMATO_EMAIL.matcher(emailValidado).matches()) {
            throw new DadosInvalidosException("Informe um e-mail válido.");
        }
        return emailValidado;
    }

    private Usuario salvarComEmailUnico(Usuario usuario) {
        try {
            // flush aqui para a violação do unique de e-mail (gravações simultâneas) estourar dentro do try
            return usuarios.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException erro) {
            if (erro.getCause() instanceof ConstraintViolationException violacao
                    && "usuarios_email_key".equals(violacao.getConstraintName())) {
                throw emailJaCadastrado();
            }
            throw erro;
        }
    }

    private static ResponseStatusException emailJaCadastrado() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "E-mail já cadastrado.");
    }

    @Transactional(readOnly = true)
    public String login(String email, String senha) {
        Usuario usuario = usuarios.findByEmail(normalizarEmail(email))
                .filter(Usuario::isAtivo)
                .filter(u -> senha != null && passwordEncoder.matches(senha, u.getSenhaCodificada()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "E-mail ou senha inválidos."));

        Instant agora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(usuario.getId().toString())
                .issuedAt(agora)
                .expiresAt(agora.plus(VALIDADE_TOKEN))
                .claim("scope", usuario.getPerfil().name())
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private static String normalizarEmail(String email) {
        return texto(email, "o e-mail").toLowerCase(Locale.ROOT);
    }
}
