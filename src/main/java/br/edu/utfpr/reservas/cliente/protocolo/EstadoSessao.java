package br.edu.utfpr.reservas.cliente.protocolo;

/** Estado imutavel retornado ao tratar uma resposta de autenticacao. */
public record EstadoSessao(String token, String role) {}
