package br.edu.utfpr.reservas.cliente.ui;

import static br.edu.utfpr.reservas.cliente.ConsoleCliente.modoGrafico;
import static br.edu.utfpr.reservas.cliente.apresentacao.FormatacaoCliente.numeroOpcao;
import static br.edu.utfpr.reservas.cliente.protocolo.ProtocoloCliente.receber;
import static br.edu.utfpr.reservas.cliente.protocolo.ProtocoloCliente.sessaoApos;

import br.edu.utfpr.reservas.cliente.protocolo.EstadoSessao;
import br.edu.utfpr.reservas.cliente.protocolo.ProtocoloCliente;
import br.edu.utfpr.reservas.cliente.rede.ConexaoCliente;
import br.edu.utfpr.reservas.comum.ui.BuscaMensagens;

import com.google.gson.JsonObject;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

/** Coordena conexao, sessao, navegacao e tarefas assicronas da janela do cliente. */
public final class PainelCliente extends JPanel {
    final JTextField host = new JTextField(17);

    final JTextField porta = new JTextField(5);

    final JButton conectar = new JButton("Conectar");

    final JLabel estadoConexao = new JLabel("Não conectado");

    final JLabel sessao = new JLabel("Desconectado");

    final JLabel mensagem = new JLabel("Informe o IP e a porta do servidor e clique em Conectar.");

    final JProgressBar progresso = new JProgressBar();

    final JTabbedPane abas = new JTabbedPane();

    final java.util.List<TelaOperacoes> telas = new ArrayList<>();

    final Map<String, JToggleButton> menuOperacoes = new LinkedHashMap<>();

    final JButton menuConexao = new JButton("Conectar por IP e porta");

    final JButton menuMensagens = new JButton("Mensagens enviadas e recebidas");

    final JPanel painelMensagens = new JPanel(new BorderLayout(8, 8));

    final JTextArea registrosMensagens = new JTextArea();

    final JButton limparMensagens = new JButton("Limpar mensagens");

    final JTextArea mensagensAoVivo = new JTextArea(registrosMensagens.getDocument());

    final JPanel painelMensagensAoVivo = new JPanel(new BorderLayout(6, 8));

    final JButton limparMensagensAoVivo = new JButton("Limpar");

    JSplitPane divisaoMensagens;

    int posicaoDivisaoMensagens = 550;

    final JButton menuSair = new JButton("0 - Encerrar o cliente");

    ConexaoCliente conexao;

    boolean ocupado;

    String email = "";

    String token;

    String role;

    final Runnable aoFechar;

    final boolean painelServidor;

    final BuscaMensagens busca = new BuscaMensagens(registrosMensagens, mensagensAoVivo);

    JComponent criarBarraBusca() {
        return busca.criarBarraBusca(
                painelServidor ? painelMensagens : this,
                this::abrirBusca,
                () -> abas.setSelectedComponent(painelMensagens));
    }

    void abrirBusca() {
        JTextArea origem =
                abas.getSelectedComponent() == painelMensagens
                        ? registrosMensagens
                        : mensagensAoVivo;
        String selecionado = origem.getSelectedText();
        abas.setSelectedComponent(painelMensagens);
        busca.focar(selecionado);
    }

    PainelCliente(Runnable aoFechar) {
        this(aoFechar, false);
    }

    PainelCliente(Runnable aoFechar, boolean painelServidor) {
        super(new BorderLayout(12, 12));
        this.aoFechar = aoFechar;
        modoGrafico = true;
        this.painelServidor = painelServidor;
        if (painelServidor) menuSair.setText("0 - Sair da administração");
        JPanel raiz = this;
        raiz.setBorder(BorderFactory.createEmptyBorder(18, 20, 14, 20));
        JPanel cabecalho = new JPanel(new BorderLayout(8, 8));
        JLabel titulo = new JLabel("Gerenciamento de salas");
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 25f));
        estadoConexao.setFont(estadoConexao.getFont().deriveFont(Font.BOLD, 18f));
        estadoConexao.setOpaque(true);
        estadoConexao.setHorizontalAlignment(SwingConstants.CENTER);
        sessao.setFont(sessao.getFont().deriveFont(Font.BOLD, 16f));
        JPanel topo = new JPanel(new BorderLayout(16, 0));
        topo.add(titulo, BorderLayout.CENTER);
        topo.add(estadoConexao, BorderLayout.EAST);
        cabecalho.add(topo, BorderLayout.NORTH);
        JPanel rede = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        rede.setBorder(BorderFactory.createTitledBorder("Conexão com o servidor escolhido"));
        host.setToolTipText(
                "Informe o IP de quem está executando o servidor. Exemplo: 192.168.1.10. Para este"
                        + " computador: 127.0.0.1.");
        porta.setToolTipText(
                "Informe a mesma porta escolhida no servidor de destino, por exemplo 20000.");
        rede.add(new JLabel("IP do servidor:"));
        rede.add(host);
        rede.add(new JLabel("Porta:"));
        rede.add(porta);
        rede.add(conectar);
        rede.add(sessao);
        cabecalho.add(rede, BorderLayout.SOUTH);
        raiz.add(cabecalho, BorderLayout.NORTH);
        for (CatalogoOperacoes.Grupo grupo : CatalogoOperacoes.grupos())
            adicionarTela(grupo.nome(), grupo.operacoes().toArray(Operacao[]::new));
        criarPainelMensagens();
        abas.addTab("Mensagens enviadas e recebidas", painelMensagens);
        raiz.add(criarMenu(), BorderLayout.WEST);
        if (painelServidor) raiz.add(abas, BorderLayout.CENTER);
        else {
            criarPainelMensagensAoVivo();
            abas.setMinimumSize(new Dimension(390, 0));
            divisaoMensagens =
                    new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, abas, painelMensagensAoVivo);
            divisaoMensagens.setBorder(BorderFactory.createEmptyBorder());
            divisaoMensagens.setDividerSize(6);
            divisaoMensagens.setResizeWeight(0.55);
            divisaoMensagens.setDividerLocation(posicaoDivisaoMensagens);
            raiz.add(divisaoMensagens, BorderLayout.CENTER);
        }
        abas.addChangeListener(
                e -> {
                    atualizarMenu();
                    atualizarMensagensAoVivo();
                });
        JPanel rodape = new JPanel(new BorderLayout(10, 0));
        progresso.setPreferredSize(new Dimension(100, 16));
        progresso.setVisible(false);
        rodape.add(mensagem, BorderLayout.CENTER);
        rodape.add(progresso, BorderLayout.EAST);
        raiz.add(rodape, BorderLayout.SOUTH);
        conectar.addActionListener(
                e -> {
                    if (conexao == null) conectar();
                    else desconectar(false);
                });
        porta.addActionListener(
                e -> {
                    if (conexao == null && !ocupado) conectar();
                });
        atualizarControles();
    }

    void criarPainelMensagens() {
        painelMensagens.setBorder(BorderFactory.createEmptyBorder(14, 12, 12, 12));
        JPanel topo = new JPanel(new BorderLayout(8, 0));
        topo.add(
                new JLabel(
                        "<html>CLIENTE &rarr; SERVIDOR: dados enviados pelo cliente.<br>SERVIDOR"
                                + " &rarr; CLIENTE: respostas enviadas pelo servidor.</html>"),
                BorderLayout.CENTER);
        topo.add(criarBarraBusca(), BorderLayout.SOUTH);
        topo.add(limparMensagens, BorderLayout.EAST);
        painelMensagens.add(topo, BorderLayout.NORTH);
        registrosMensagens.setEditable(false);
        registrosMensagens.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        painelMensagens.add(new JScrollPane(registrosMensagens), BorderLayout.CENTER);
        limparMensagens.addActionListener(e -> registrosMensagens.setText(""));
        menuMensagens.addActionListener(e -> abas.setSelectedComponent(painelMensagens));
    }

    @Override
    public void removeNotify() {
        busca.close();
        super.removeNotify();
    }

    void criarPainelMensagensAoVivo() {
        painelMensagensAoVivo.setBorder(BorderFactory.createEmptyBorder(10, 8, 8, 0));
        painelMensagensAoVivo.setMinimumSize(new Dimension(320, 0));
        JPanel cabecalho = new JPanel(new BorderLayout(4, 6));
        JLabel titulo = new JLabel("Mensagens desta conexão");
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD));
        cabecalho.add(titulo, BorderLayout.NORTH);
        cabecalho.add(
                new JLabel(
                        "<html>CLIENTE &rarr; SERVIDOR: enviados<br>SERVIDOR &rarr; CLIENTE:"
                                + " recebidos</html>"),
                BorderLayout.CENTER);
        JPanel botoes = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        JButton ampliar = new JButton("Ampliar / buscar (Ctrl+F)");
        ampliar.addActionListener(e -> abrirBusca());
        limparMensagensAoVivo.addActionListener(e -> limparMensagens.doClick(0));
        botoes.add(ampliar);
        botoes.add(limparMensagensAoVivo);
        cabecalho.add(botoes, BorderLayout.SOUTH);
        painelMensagensAoVivo.add(cabecalho, BorderLayout.NORTH);
        mensagensAoVivo.setEditable(false);
        mensagensAoVivo.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        mensagensAoVivo.setLineWrap(true);
        painelMensagensAoVivo.add(new JScrollPane(mensagensAoVivo), BorderLayout.CENTER);
    }

    void atualizarMensagensAoVivo() {
        if (divisaoMensagens == null) return;
        boolean mostrar = abas.getSelectedComponent() != painelMensagens;
        if (mostrar == (divisaoMensagens.getRightComponent() != null)) return;
        if (mostrar) {
            divisaoMensagens.setRightComponent(painelMensagensAoVivo);
            divisaoMensagens.setDividerSize(6);
            divisaoMensagens.setDividerLocation(
                    Math.min(
                            posicaoDivisaoMensagens,
                            Math.max(390, divisaoMensagens.getWidth() - 326)));
        } else {
            posicaoDivisaoMensagens = divisaoMensagens.getDividerLocation();
            divisaoMensagens.setRightComponent(null);
            divisaoMensagens.setDividerSize(0);
        }
    }

    void registrarMensagem(String titulo, String texto) {
        String hora =
                java.time.LocalTime.now(java.time.ZoneId.of("America/Sao_Paulo"))
                        .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"));
        String registro =
                "=============================\n[" + hora + "] " + titulo + "\n" + texto + "\n\n";
        Runnable atualizar =
                () -> {
                    registrosMensagens.append(registro);
                    int tamanho = registrosMensagens.getDocument().getLength();
                    if (tamanho > 200000) {
                        int corte =
                                registrosMensagens
                                        .getText()
                                        .indexOf(
                                                "\n=============================\n[",
                                                tamanho - 160000);
                        try {
                            registrosMensagens
                                    .getDocument()
                                    .remove(0, corte >= 0 ? corte + 1 : tamanho - 160000);
                        } catch (javax.swing.text.BadLocationException ignored) {
                        }
                    }
                    if (!busca.ativa())
                        busca.rolarPara(registrosMensagens.getDocument().getLength());
                };
        if (SwingUtilities.isEventDispatchThread()) atualizar.run();
        else SwingUtilities.invokeLater(atualizar);
    }

    JsonObject pedido(String op) {
        return ProtocoloCliente.pedido(op, token);
    }

    JsonObject trocar(ConexaoCliente conexao, JsonObject request) throws IOException {
        JsonObject response = receber(conexao, request);
        EstadoSessao estado = sessaoApos(response, request, token, role);
        token = estado.token();
        role = estado.role();
        return response;
    }

    void solicitarEndereco() {
        if (conexao == null) {
            host.requestFocusInWindow();
            informar("Digite o IP e a porta da outra pessoa e clique em Conectar.", false);
        } else informar("Desconecte para informar outro IP ou outra porta.", false);
    }

    boolean conectadoAoServidorLocal(int numero) {
        return conexao != null && conexao.nesteComputador(numero);
    }

    void servidorLocalEncerrado(int numero) {
        if (conectadoAoServidorLocal(numero)) {
            finalizarConexao(false);
            informar(
                    "Servidor deste computador encerrado. Informe o destino e conecte quando"
                            + " quiser.",
                    false);
        }
    }

    boolean ocupado() {
        return ocupado;
    }

    void adicionarTela(String nome, Operacao... operacoes) {
        TelaOperacoes tela = new TelaOperacoes(this, operacoes);
        telas.add(tela);
        abas.addTab(nome, tela);
    }

    JComponent criarMenu() {
        JPanel painel = new JPanel();
        painel.setLayout(new BoxLayout(painel, BoxLayout.Y_AXIS));
        painel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));
        JLabel titulo = new JLabel(painelServidor ? "OPERAÇÕES DO SERVIDOR" : "MENU DO CLIENTE");
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD));
        painel.add(titulo);
        painel.add(Box.createVerticalStrut(8));
        menuConexao.setAlignmentX(LEFT_ALIGNMENT);
        menuConexao.setMaximumSize(new Dimension(Integer.MAX_VALUE, 31));
        menuConexao.addActionListener(e -> conectar.doClick(0));
        painel.add(menuConexao);
        painel.add(Box.createVerticalStrut(4));
        menuMensagens.setAlignmentX(LEFT_ALIGNMENT);
        menuMensagens.setMaximumSize(new Dimension(Integer.MAX_VALUE, 31));
        painel.add(menuMensagens);
        ButtonGroup grupo = new ButtonGroup();
        for (int numero = 1; numero <= 21; numero++) {
            if (numero == 1 || numero == 7 || numero == 11 || numero == 16) {
                painel.add(Box.createVerticalStrut(10));
                JLabel secao =
                        new JLabel(
                                numero == 1
                                        ? "EP1 • Minha conta"
                                        : numero == 7
                                                ? "EP2 • Usuários (ADM)"
                                                : numero == 11
                                                        ? "EP2 • Salas e agenda"
                                                        : "EP3 • Cliente • Itens b–f");
                secao.setFont(secao.getFont().deriveFont(Font.BOLD));
                painel.add(secao);
                painel.add(Box.createVerticalStrut(4));
            }
            for (TelaOperacoes tela : telas)
                for (int i = 0; i < tela.acoes.getItemCount(); i++) {
                    Operacao operacao = tela.acoes.getItemAt(i);
                    if (numeroOpcao(operacao.op()) != numero) continue;
                    JToggleButton botao = new JToggleButton(operacao.toString());
                    botao.setHorizontalAlignment(SwingConstants.LEFT);
                    botao.setAlignmentX(LEFT_ALIGNMENT);
                    botao.setMaximumSize(new Dimension(Integer.MAX_VALUE, 31));
                    botao.setToolTipText(operacao.ajuda());
                    grupo.add(botao);
                    painel.add(botao);
                    menuOperacoes.put(operacao.op(), botao);
                    botao.addActionListener(
                            e -> {
                                if (ocupado || conexao == null || !permitido(operacao.op())) return;
                                tela.acoes.setSelectedItem(operacao);
                                abas.setSelectedComponent(tela);
                                atualizarMenu();
                                if (operacao.op().equals("check_availability")) tela.enviar();
                                for (JComponent entrada : tela.entradas.values()) {
                                    entrada.requestFocusInWindow();
                                    break;
                                }
                            });
                }
        }
        painel.add(Box.createVerticalStrut(12));
        menuSair.setAlignmentX(LEFT_ALIGNMENT);
        menuSair.setMaximumSize(new Dimension(Integer.MAX_VALUE, 31));
        menuSair.addActionListener(e -> desconectar(true));
        painel.add(menuSair);
        painel.add(Box.createVerticalGlue());
        JScrollPane rolagem = new JScrollPane(painel);
        rolagem.setBorder(BorderFactory.createEmptyBorder());
        rolagem.setPreferredSize(new Dimension(330, 600));
        rolagem.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        rolagem.getVerticalScrollBar().setUnitIncrement(24);
        return rolagem;
    }

    void atualizarMenu() {
        if (abas.getSelectedComponent() instanceof TelaOperacoes tela) {
            JToggleButton atual = menuOperacoes.get(tela.operacao().op());
            if (atual != null) atual.setSelected(true);
        }
        menuConexao.setEnabled(!ocupado);
        menuConexao.setText(
                conexao == null ? "Conectar por IP e porta" : "Desconectar do servidor");
        menuSair.setEnabled(!ocupado);
        for (var item : menuOperacoes.entrySet()) {
            item.getValue().setEnabled(!ocupado && conexao != null && permitido(item.getKey()));
            String requisito =
                    conexao == null
                            ? "Conecte-se ao servidor primeiro."
                            : token == null && !Set.of("register", "login").contains(item.getKey())
                                    ? "Entre na conta pela opção 2."
                                    : !permitido(item.getKey())
                                            ? token != null
                                                            && Set.of("register", "login")
                                                                    .contains(item.getKey())
                                                    ? "Saia da conta pela opção 5 para usar esta"
                                                            + " opção."
                                                    : "Esta opção exige uma conta de administrador."
                                            : null;
            if (requisito != null) item.getValue().setToolTipText(requisito);
            else item.getValue().setToolTipText(item.getValue().getText());
        }
    }

    void conectar() {
        String endereco = host.getText().trim();
        if (endereco.isEmpty()) {
            informar("Informe o IP do servidor de destino. Exemplo: 192.168.1.10.", true);
            host.requestFocusInWindow();
            return;
        }
        int numero;
        try {
            numero = Integer.parseInt(porta.getText().trim());
            if (numero < 1 || numero > 65535) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            informar("Informe a porta do servidor de destino, de 1 a 65535.", true);
            porta.requestFocusInWindow();
            return;
        }
        tarefa(
                "Conectando ao servidor...",
                () -> {
                    return new ConexaoCliente(endereco, numero, this::registrarMensagem);
                },
                resultado -> {
                    conexao = resultado;
                    informar("Conectado. Entre ou crie sua conta.", false);
                });
    }

    void desconectar(boolean fechar) {
        desconectar(fechar, () -> {});
    }

    void desconectar(boolean fechar, Runnable depois) {
        if (ocupado) {
            informar("Aguarde a operação em andamento antes de fechar ou desconectar.", true);
            return;
        }
        if (conexao != null && token != null) {
            JsonObject requisicao = pedido("logout");
            tarefa(
                    "Encerrando a sessão...",
                    () -> trocar(conexao, requisicao),
                    resposta -> {
                        if (resposta.get("status").getAsString().startsWith("2") || token == null) {
                            finalizarConexao(fechar);
                            depois.run();
                        } else
                            informar(
                                    resposta.get("message").getAsString()
                                            + " Tente sair novamente.",
                                    true);
                    });
        } else {
            finalizarConexao(fechar);
            depois.run();
        }
    }

    void finalizarConexao(boolean fechar) {
        if (conexao != null) conexao.close();
        conexao = null;
        token = null;
        role = null;
        limparSessao();
        atualizarControles();
        informar("Desconectado.", false);
        if (fechar) aoFechar.run();
    }

    void limparSessao() {
        email = "";
        for (TelaOperacoes tela : telas) {
            tela.scopeReservas = "mine";
            tela.limparResultado();
            tela.formulario();
        }
        if (abas.getSelectedComponent() != painelMensagens) abas.setSelectedIndex(0);
    }

    void informar(String texto, boolean erro) {
        mensagem.setText(texto);
        mensagem.setToolTipText(texto);
        mensagem.setForeground(erro ? new Color(170, 35, 35) : new Color(25, 100, 65));
    }

    boolean permitido(String op) {
        if (op.equals("login") || op.equals("register")) return token == null;
        if (token == null) return false;
        return !(op.startsWith("admin_")
                        || Set.of("create_room", "update_room", "delete_room").contains(op))
                || "admin".equals(role);
    }

    void atualizarControles() {
        host.setEnabled(!ocupado && conexao == null);
        porta.setEnabled(!ocupado && conexao == null);
        conectar.setEnabled(!ocupado);
        conectar.setText(conexao == null ? "Conectar" : "Desconectar");
        boolean conectado = conexao != null && conexao.aberta();
        Color corConexao = conectado ? new Color(22, 101, 52) : new Color(153, 27, 27);
        estadoConexao.setText(conectado ? "Conectado" : "Não conectado");
        estadoConexao.setForeground(corConexao);
        estadoConexao.setBackground(
                conectado ? new Color(220, 252, 231) : new Color(254, 226, 226));
        estadoConexao.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(corConexao),
                        BorderFactory.createEmptyBorder(7, 14, 7, 14)));
        estadoConexao.setToolTipText(
                conectado
                        ? "Conexão aberta com " + conexao.endereco() + ":" + conexao.porta()
                        : "Sem conexão ativa com o servidor. Informe o IP e a porta para"
                                + " conectar.");
        sessao.setForeground(corConexao);
        sessao.setText(
                !conectado
                        ? "Não conectado"
                        : token == null
                                ? "Conectado • sem login"
                                : email
                                        + " • "
                                        + ("admin".equals(role) ? "Administrador" : "Usuário"));
        for (TelaOperacoes tela : telas) {
            habilitar(tela, !ocupado && conexao != null);
            tela.executar.setEnabled(
                    !ocupado && conexao != null && permitido(tela.operacao().op()));
        }
        for (int i = 0; i < abas.getTabCount(); i++)
            abas.setEnabledAt(
                    i,
                    abas.getComponentAt(i) == painelMensagens
                            || !ocupado
                                    && (i == 0
                                            ? token == null
                                            : token != null && (i < 4 || "admin".equals(role))));
        if (!ocupado && !abas.isEnabledAt(abas.getSelectedIndex()))
            abas.setSelectedIndex(token == null ? 0 : 2);
        progresso.setVisible(ocupado);
        progresso.setIndeterminate(ocupado);
        atualizarMenu();
    }

    static void habilitar(java.awt.Component componente, boolean habilitado) {
        componente.setEnabled(habilitado);
        if (componente instanceof java.awt.Container container)
            for (java.awt.Component filho : container.getComponents()) habilitar(filho, habilitado);
    }

    <T> void tarefa(
            String descricao,
            java.util.concurrent.Callable<T> acao,
            java.util.function.Consumer<T> sucesso) {
        if (ocupado) return;
        ocupado = true;
        informar(descricao, false);
        atualizarControles();
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return acao.call();
            }

            @Override
            protected void done() {
                ocupado = false;
                try {
                    sucesso.accept(get());
                } catch (Exception e) {
                    Throwable causa =
                            e instanceof java.util.concurrent.ExecutionException ? e.getCause() : e;
                    informar(
                            "Não foi possível concluir: "
                                    + causa.getMessage()
                                    + ". Os campos foram mantidos.",
                            true);
                } finally {
                    atualizarControles();
                }
            }
        }.execute();
    }
}
