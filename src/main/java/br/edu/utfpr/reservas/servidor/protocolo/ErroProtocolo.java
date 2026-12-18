package br.edu.utfpr.reservas.servidor.protocolo;

/** Rejeicao de negocio com o status e a mensagem previstos no protocolo. */
public final class ErroProtocolo extends RuntimeException {
    public final String status;

    public ErroProtocolo(String status, String message) {
        super(message);
        this.status = status;
    }
}
