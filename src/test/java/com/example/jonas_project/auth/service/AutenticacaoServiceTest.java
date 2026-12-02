package com.example.jonas_project.auth.service;

import com.example.jonas_project.common.exception.DadosInvalidosException;
import com.example.jonas_project.common.exception.RecursoNaoEncontradoException;
import com.example.jonas_project.usuario.entity.PerfilUsuario;
import com.example.jonas_project.usuario.entity.Usuario;
import com.example.jonas_project.usuario.repository.UsuarioRepository;
import com.example.jonas_project.common.config.SegurancaConfig;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.SecretKey;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AutenticacaoServiceTest {
    private final SegurancaConfig config = new SegurancaConfig();
    private final SecretKey chave = config.chaveJwt("segredo-de-teste-com-mais-de-32-bytes!!");
    private final PasswordEncoder passwordEncoder = config.passwordEncoder();

    private final Map<String, Usuario> banco = new HashMap<>();
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final JwtDecoder decoder = config.jwtDecoder(chave, usuarios);
    private final AutenticacaoService service =
            new AutenticacaoService(usuarios, passwordEncoder, config.jwtEncoder(chave));

    AutenticacaoServiceTest() {
        when(usuarios.existsByEmail(anyString())).thenAnswer(i -> banco.containsKey(i.<String>getArgument(0)));
        when(usuarios.findByEmail(anyString())).thenAnswer(i -> Optional.ofNullable(banco.get(i.<String>getArgument(0))));
        when(usuarios.findById(any())).thenAnswer(i -> banco.values().stream()
                .filter(usuario -> usuario.getId().equals(i.getArgument(0)))
                .findFirst());
        when(usuarios.buscarFuncionario(any())).thenCallRealMethod();
        when(usuarios.saveAndFlush(any())).thenAnswer(i -> {
            Usuario u = i.getArgument(0);
            if (u.getId() == null) {
                ReflectionTestUtils.setField(u, "id", (long) banco.size() + 1);
            }
            banco.values().remove(u);
            banco.put(u.getEmail(), u);
            return u;
        });
    }

    @Test
    void cadastroDeFuncionarioCriaPerfilFuncionarioComAsMesmasValidacoes() {
        Usuario usuario = service.cadastrarFuncionario("Bia", "Bia@Example.com", "senha-forte");

        assertEquals(PerfilUsuario.FUNCIONARIO, usuario.getPerfil());
        assertEquals("FUNCIONARIO", decoder.decode(service.login("bia@example.com", "senha-forte")).getClaimAsString("scope"));
        assertThrows(DadosInvalidosException.class, () -> service.cadastrarFuncionario("Bia", "outra@example.com", "curta"));
        ResponseStatusException duplicado = assertThrows(ResponseStatusException.class,
                () -> service.cadastrarFuncionario("Bia", "bia@example.com", "senha-forte"));
        assertEquals(HttpStatus.CONFLICT, duplicado.getStatusCode());
    }

    @Test
    void atualizacaoDeFuncionarioValidaDadosEEmailUnico() {
        Usuario funcionario = service.cadastrarFuncionario("Bia", "bia@example.com", "senha-forte");
        Usuario cliente = service.cadastrar("Caio", "caio@example.com", "senha-forte");

        service.atualizarFuncionario(funcionario.getId(), " Beatriz ", "Beatriz@Example.com");
        assertEquals("Beatriz", funcionario.getNome());
        assertEquals("beatriz@example.com", funcionario.getEmail());
        service.atualizarFuncionario(funcionario.getId(), "Beatriz Souza", "beatriz@example.com");

        ResponseStatusException duplicado = assertThrows(ResponseStatusException.class,
                () -> service.atualizarFuncionario(funcionario.getId(), "Beatriz", "caio@example.com"));
        assertEquals(HttpStatus.CONFLICT, duplicado.getStatusCode());
        assertThrows(DadosInvalidosException.class,
                () -> service.atualizarFuncionario(funcionario.getId(), "Beatriz", "sem-arroba"));
        assertThrows(RecursoNaoEncontradoException.class,
                () -> service.atualizarFuncionario(cliente.getId(), "Outro", "outro@example.com"));
        assertEquals("caio@example.com", cliente.getEmail());
    }

    @Test
    void cadastroCriaClienteComSenhaCodificadaELoginEmiteTokenValido() {
        Usuario usuario = service.cadastrar("Ana", " Ana@Example.com ", "senha-forte");

        assertEquals(PerfilUsuario.CLIENTE, usuario.getPerfil());
        assertNotEquals("senha-forte", usuario.getSenhaCodificada());

        Jwt jwt = decoder.decode(service.login("ANA@example.com", "senha-forte"));
        assertEquals(usuario.getId().toString(), jwt.getSubject());
        assertEquals("CLIENTE", jwt.getClaimAsString("scope"));
    }

    @Test
    void emailDuplicadoRetornaConflito() {
        service.cadastrar("Ana", "ana@example.com", "senha-forte");

        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> service.cadastrar("Outra", "ANA@example.com", "senha-forte"));
        assertEquals(HttpStatus.CONFLICT, erro.getStatusCode());
    }

    @Test
    void cadastroSimultaneoQueViolaUniqueDoBancoRetornaConflito() {
        // os dois pedidos passaram pelo existsByEmail; o segundo esbarra no unique do banco
        ConstraintViolationException violacao = mock(ConstraintViolationException.class);
        when(violacao.getConstraintName()).thenReturn("usuarios_email_key");
        doThrow(new DataIntegrityViolationException("E-mail duplicado", violacao)).when(usuarios).saveAndFlush(any());

        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> service.cadastrar("Ana", "ana@example.com", "senha-forte"));
        assertEquals(HttpStatus.CONFLICT, erro.getStatusCode());
    }

    @Test
    void senhaForaDosLimitesEhRejeitada() {
        assertThrows(DadosInvalidosException.class, () -> service.cadastrar("Ana", "ana@example.com", "curta"));
        assertThrows(DadosInvalidosException.class, () -> service.cadastrar("Ana", "ana@example.com", "a".repeat(73)));
        assertThrows(DadosInvalidosException.class, () -> service.cadastrar("Ana", "ana@example.com", "é".repeat(37)));
    }

    @Test
    void validaEmailENomeAntesDeGravar() {
        assertThrows(DadosInvalidosException.class, () -> service.cadastrar("Ana", "sem-arroba", "senha-forte"));
        assertThrows(DadosInvalidosException.class, () -> service.cadastrar("Ana", "ana@example", "senha-forte"));
        assertThrows(DadosInvalidosException.class,
                () -> service.cadastrar("Ana", "a".repeat(250) + "@example.com", "senha-forte"));
        assertThrows(DadosInvalidosException.class,
                () -> service.cadastrar("A".repeat(256), "ana@example.com", "senha-forte"));
        assertEquals(0, banco.size());
    }

    @Test
    void falhaDeIntegridadeDiferenteDeEmailDuplicadoEhPropagada() {
        DataIntegrityViolationException falha = new DataIntegrityViolationException("Outra restrição");
        doThrow(falha).when(usuarios).saveAndFlush(any());

        assertEquals(falha, assertThrows(DataIntegrityViolationException.class,
                () -> service.cadastrar("Ana", "ana@example.com", "senha-forte")));
    }

    @Test
    void loginFalhaComSenhaErradaEmailInexistenteOuUsuarioInativo() {
        service.cadastrar("Ana", "ana@example.com", "senha-forte");

        assertNaoAutorizado("ana@example.com", "senha-errada");
        assertNaoAutorizado("ninguem@example.com", "senha-forte");

        banco.get("ana@example.com").desativar();
        assertNaoAutorizado("ana@example.com", "senha-forte");
    }

    @Test
    void tokenEmitidoPerdeAValidadeAoDesativarContaOuMudarPerfil() {
        Usuario usuario = service.cadastrar("Ana", "ana@example.com", "senha-forte");
        String token = service.login(usuario.getEmail(), "senha-forte");

        usuario.desativar();
        assertThrows(JwtValidationException.class, () -> decoder.decode(token));

        usuario.ativar();
        ReflectionTestUtils.setField(usuario, "perfil", PerfilUsuario.FUNCIONARIO);
        assertThrows(JwtValidationException.class, () -> decoder.decode(token));
    }

    private void assertNaoAutorizado(String email, String senha) {
        ResponseStatusException erro = assertThrows(ResponseStatusException.class, () -> service.login(email, senha));
        assertEquals(HttpStatus.UNAUTHORIZED, erro.getStatusCode());
    }
}
