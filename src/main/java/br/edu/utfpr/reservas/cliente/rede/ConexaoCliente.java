package br.edu.utfpr.reservas.cliente.rede;

import static br.edu.utfpr.reservas.cliente.ConsoleCliente.aviso;
import static br.edu.utfpr.reservas.cliente.ConsoleCliente.exibir;
import static br.edu.utfpr.reservas.comum.JsonProtocolo.JSON_FORMATADO;

import br.edu.utfpr.reservas.comum.JsonProtocolo;
import br.edu.utfpr.reservas.comum.TransporteJson;

import com.google.gson.JsonObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.CharacterCodingException;
import java.util.HexFormat;

/** Conexao TCP com reconexao, reenvio e observacao das mensagens; nao acessa componentes Swing. */
public final class ConexaoCliente implements AutoCloseable {
    private final String ip;
    private final int porta;
    private Socket socket;
    private InputStream in;
    private OutputStream out;
    private InetAddress destino;
    private final java.util.function.BiConsumer<String, String> observador;

    public ConexaoCliente(String ip, int porta) throws IOException {
        this(ip, porta, null);
    }

    public ConexaoCliente(
            String ip, int porta, java.util.function.BiConsumer<String, String> observador)
            throws IOException {
        this.ip = ip;
        this.porta = porta;
        this.observador = observador;
        conectar();
    }

    private void conectar() throws IOException {
        close();
        Socket nova = new Socket();
        try {
            nova.connect(new InetSocketAddress(ip, porta), 5000);
            nova.setSoTimeout(15000);
            InputStream entrada = new BufferedInputStream(nova.getInputStream());
            OutputStream saida = new BufferedOutputStream(nova.getOutputStream());
            socket = nova;
            destino = nova.getInetAddress();
            in = entrada;
            out = saida;
            registrar(
                    "CONECTADO",
                    "Servidor: "
                            + ip
                            + ":"
                            + porta
                            + " | Cliente: "
                            + nova.getLocalSocketAddress());
        } catch (IOException e) {
            try {
                nova.close();
            } catch (IOException fechamento) {
                e.addSuppressed(fechamento);
            }
            registrar("ERRO DE CONEXÃO", e.getMessage());
            throw e;
        }
    }

    public boolean aberta() {
        Socket atual = socket;
        return atual != null && atual.isConnected() && !atual.isClosed();
    }

    public boolean nesteComputador(int numero) {
        if (porta != numero || destino == null) return false;
        try {
            return destino.isLoopbackAddress()
                    || NetworkInterface.getByInetAddress(destino) != null;
        } catch (SocketException e) {
            return false;
        }
    }

    private void registrar(String titulo, String texto) {
        if (observador != null)
            observador.accept(titulo + " • Servidor: " + ip + ":" + porta, texto);
    }

    private String mensagemRecebida(byte[] bytes) {
        String texto;
        try {
            texto = TransporteJson.decodificar(bytes);
        } catch (CharacterCodingException e) {
            return "Resposta com UTF-8 inválido. Bytes: " + HexFormat.of().formatHex(bytes);
        }
        try {
            return JSON_FORMATADO.toJson(JsonProtocolo.analisarElemento(texto));
        } catch (RuntimeException e) {
            return texto;
        }
    }

    public byte[] trocar(JsonObject request) throws IOException {
        byte[] dados = TransporteJson.serializarRequisicao(request);
        for (int tentativa = 0; tentativa < 2; tentativa++) {
            try {
                if (socket == null) conectar();
                out.write(dados);
                out.flush();
                exibir("CLIENTE -> SERVIDOR", request);
                if (observador != null)
                    registrar("CLIENTE -> SERVIDOR", JSON_FORMATADO.toJson(request));
                byte[] bytes = TransporteJson.lerResposta(in);
                if (bytes == null) throw new EOFException("Servidor fechou a conexao.");
                if (observador != null) registrar("SERVIDOR -> CLIENTE", mensagemRecebida(bytes));
                return bytes;
            } catch (IOException e) {
                registrar("CONEXÃO INTERROMPIDA", e.getMessage());
                close();
                if (tentativa == 1) throw e;
                aviso(
                        "RECONEXAO",
                        "ConexaoCliente interrompida. Reconectando e reenviando o mesmo pedido...");
                registrar("RECONEXAO", "Reconectando e reenviando o mesmo pedido...");
            }
        }
        throw new IOException("Nao foi possivel receber a resposta.");
    }

    @Override
    public void close() {
        if (socket != null)
            try {
                socket.close();
            } catch (IOException e) {
            }
        socket = null;
        in = null;
        out = null;
    }

    public String endereco() {
        return ip;
    }

    public int porta() {
        return porta;
    }
}
