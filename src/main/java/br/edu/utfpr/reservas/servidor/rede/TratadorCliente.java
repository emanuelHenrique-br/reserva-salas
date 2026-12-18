package br.edu.utfpr.reservas.servidor.rede;

import static br.edu.utfpr.reservas.servidor.ConsoleServidor.aviso;
import static br.edu.utfpr.reservas.servidor.ConsoleServidor.exibir;
import static br.edu.utfpr.reservas.servidor.ConsoleServidor.registrarMensagem;
import static br.edu.utfpr.reservas.servidor.protocolo.Respostas.resposta;

import br.edu.utfpr.reservas.comum.JsonProtocolo;
import br.edu.utfpr.reservas.comum.TransporteJson;
import br.edu.utfpr.reservas.servidor.protocolo.ProcessadorRequisicoes;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.CharacterCodingException;

/** Atende uma conexao TCP sem misturar transporte com persistencia ou regras de reserva. */
public final class TratadorCliente extends Thread {
    private final Socket clientSocket;
    private final ProcessadorRequisicoes processador;

    public TratadorCliente(Socket socket, ProcessadorRequisicoes processador) {
        this.clientSocket = socket;
        this.processador = processador;
    }

    @Override
    public void run() {
        String cliente = clientSocket.getRemoteSocketAddress().toString();
        aviso("CLIENTE_CONECTADO", "Cliente conectado: " + cliente);
        try (Socket socket = clientSocket;
                InputStream in = new BufferedInputStream(socket.getInputStream());
                OutputStream out = new BufferedOutputStream(socket.getOutputStream())) {
            byte[] bytes;
            while ((bytes = TransporteJson.lerRequisicao(in)) != null) {
                JsonObject result;
                if (bytes.length >= 8192) {
                    aviso("RECEBIDO", "Mensagem de " + cliente + " acima do limite de 8192 bytes.");
                    result =
                            processador.respostaComHistorico(
                                    cliente,
                                    null,
                                    resposta("error", "400", "Mensagem excede o tamanho maximo"));
                } else {
                    try {
                        String texto = TransporteJson.decodificar(bytes);
                        registrarMensagem(cliente, texto);
                        result =
                                processador.processar(JsonProtocolo.analisarObjeto(texto), cliente);
                    } catch (JsonParseException | CharacterCodingException e) {
                        if (e instanceof CharacterCodingException)
                            aviso("RECEBIDO", "Mensagem de " + cliente + " com UTF-8 invalido.");
                        result =
                                processador.respostaComHistorico(
                                        cliente,
                                        null,
                                        resposta("error", "400", "Requisicao invalida"));
                    }
                }
                TransporteJson.enviar(out, result);
                exibir("SERVIDOR -> CLIENTE • Cliente: " + cliente, result);
            }
        } catch (SocketTimeoutException e) {
            aviso("CONEXAO_INATIVA", "ConexaoCliente inativa encerrada: " + cliente);
        } catch (IOException e) {
            aviso("ERRO", "ConexaoCliente interrompida: " + cliente);
        } finally {
            aviso("CLIENTE_DESCONECTADO", "Cliente desconectado: " + cliente);
        }
    }
}
