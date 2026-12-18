package br.edu.utfpr.reservas.servidor.ui;

import static br.edu.utfpr.reservas.comum.Protocolo.VERSAO_PROTOCOLO;
import static br.edu.utfpr.reservas.servidor.ConsoleServidor.PREFIXO_CADASTRADOS;
import static br.edu.utfpr.reservas.servidor.ConsoleServidor.PREFIXO_LOGADOS;
import static br.edu.utfpr.reservas.servidor.ConsoleServidor.PREFIXO_RESERVAS;
import static br.edu.utfpr.reservas.servidor.ConsoleServidor.PREFIXO_SALAS;
import static br.edu.utfpr.reservas.servidor.rede.ProcessosJava.comandoServidor;
import static br.edu.utfpr.reservas.servidor.rede.ProcessosJava.encerrarFilho;

import br.edu.utfpr.reservas.comum.ui.BuscaMensagens;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.BindException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;

/**
 * Controles Swing do servidor; os dados recebidos do processo filho atualizam as tabelas locais.
 */
public final class JanelaServidor extends JFrame {
    private final JTextField porta = new JTextField("5000", 6);
    private final JTextField banco = new JTextField("reservas.db", 30);
    private final JButton iniciar = new JButton("Iniciar servidor");
    private final JButton parar = new JButton("Parar servidor");
    private final JButton escolher = new JButton("Escolher arquivo...");
    private final JLabel estado = new JLabel("Servidor parado");
    private final JTextArea registros = new JTextArea();

    private final Map<Integer, JButton> menuOpcoes = new LinkedHashMap<>();
    private final JTabbedPane paineis = new JTabbedPane();
    private final javax.swing.table.DefaultTableModel modeloLogados =
            new javax.swing.table.DefaultTableModel(
                    new String[] {"Usuário", "E-mail", "Perfil"}, 0) {
                @Override
                public boolean isCellEditable(int linha, int coluna) {
                    return false;
                }
            };
    private final JLabel resumoLogados = new JLabel("Servidor parado • 0 usuários logados");
    private final JPanel painelLogados = new JPanel(new BorderLayout(8, 10));
    private final JPanel painelCadastros = new JPanel(new BorderLayout(8, 10));
    private final javax.swing.table.DefaultTableModel modeloCadastros =
            new javax.swing.table.DefaultTableModel(
                    new String[] {"Usuário", "E-mail", "Perfil", "Data do cadastro"}, 0) {
                @Override
                public boolean isCellEditable(int linha, int coluna) {
                    return false;
                }
            };
    private final JLabel resumoCadastros =
            new JLabel("Inicie o servidor para listar os usuários cadastrados.");
    private final JPanel painelSalas = new JPanel(new BorderLayout(8, 10));
    private final JPanel painelReservas = new JPanel(new BorderLayout(8, 10));
    private final JPanel painelItensEP3 = criarPainelItensEP3();
    private final javax.swing.table.DefaultTableModel modeloSalas =
            modeloTabela(
                    "ID da sala",
                    "Nome da sala",
                    "Capacidade",
                    "Localização",
                    "Situação",
                    "Recursos",
                    "Horários UTFPR");
    private final javax.swing.table.DefaultTableModel modeloReservas =
            modeloTabela(
                    "ID da reserva",
                    "ID da sala",
                    "Sala",
                    "Usuário",
                    "Data",
                    "Início",
                    "Fim",
                    "Assunto",
                    "Participantes");
    private final JLabel resumoSalas = new JLabel("Inicie o servidor para listar as salas.");
    private final JLabel resumoReservas = new JLabel("Inicie o servidor para listar as reservas.");
    private volatile Process processo;
    private boolean iniciando;
    private boolean parando;
    private boolean pronto;
    private boolean fecharAoEncerrar;
    private String falhaInicializacao;
    private final Thread encerramento;

    private final BuscaMensagens busca = new BuscaMensagens(registros, registros);

    private void abrirBusca() {
        paineis.setSelectedIndex(0);
        busca.focar(registros.getSelectedText());
    }

    public JanelaServidor(String[] args) {
        super("Salas • Servidor | Protocolo " + VERSAO_PROTOCOLO);
        encerramento =
                new Thread(
                        () -> {
                            try {
                                encerrarFilho(processo);
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                            }
                        },
                        "encerrar-servidor-da-janela");
        Runtime.getRuntime().addShutdownHook(encerramento);
        for (int i = 0; i + 1 < args.length; i++) {
            if (args[i].equals("--port")) porta.setText(args[++i]);
            else if (args[i].equals("--db")) banco.setText(args[++i]);
        }
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(1100, 720));
        setSize(1380, 860);
        setLocationRelativeTo(null);
        JPanel raiz = new JPanel(new BorderLayout(12, 12));
        raiz.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));
        paineis.addTab("Controle do servidor", raiz);
        configurarTabelaServidor(
                painelSalas,
                modeloSalas,
                resumoSalas,
                "Salas deste servidor. Cadastros e alterações são feitos na janela Cliente com uma"
                        + " conta de administrador.");
        paineis.addTab("Salas", painelSalas);
        painelLogados.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));
        JTable tabelaLogados = new JTable(modeloLogados);
        tabelaLogados.setRowHeight(28);
        tabelaLogados.setAutoCreateRowSorter(true);
        tabelaLogados.setFillsViewportHeight(true);
        painelLogados.add(resumoLogados, BorderLayout.NORTH);
        painelLogados.add(new JScrollPane(tabelaLogados), BorderLayout.CENTER);
        painelLogados.add(
                new JLabel(
                        "Atualização automática após as operações e a cada segundo na expiração."
                                + " Fechar a conexão não encerra a sessão."),
                BorderLayout.SOUTH);
        paineis.addTab("h) Usuários logados", painelLogados);
        painelCadastros.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));
        JTable tabelaCadastros = new JTable(modeloCadastros);
        tabelaCadastros.setRowHeight(28);
        tabelaCadastros.setAutoCreateRowSorter(true);
        tabelaCadastros.setFillsViewportHeight(true);
        painelCadastros.add(resumoCadastros, BorderLayout.NORTH);
        painelCadastros.add(new JScrollPane(tabelaCadastros), BorderLayout.CENTER);
        painelCadastros.add(
                new JLabel(
                        "Todos os cadastros deste servidor. A lista acompanha cadastros, alterações"
                                + " e exclusões automaticamente."),
                BorderLayout.SOUTH);
        paineis.addTab("Usuários cadastrados", painelCadastros);
        configurarTabelaServidor(
                painelReservas,
                modeloReservas,
                resumoReservas,
                "Reservas de todos os usuários deste servidor. Criações, alterações e cancelamentos"
                        + " aparecem automaticamente.");
        paineis.addTab("Reservas", painelReservas);
        paineis.addTab("EP3 • Itens g–n", painelItensEP3);
        setContentPane(paineis);
        JPanel topo = new JPanel(new BorderLayout(8, 12));
        JLabel titulo = new JLabel("Servidor de salas");
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 25f));
        topo.add(titulo, BorderLayout.NORTH);
        JPanel configuracao = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        configuracao.add(new JLabel("Porta:"));
        configuracao.add(porta);
        configuracao.add(new JLabel("Banco:"));
        configuracao.add(banco);
        configuracao.add(escolher);
        topo.add(configuracao, BorderLayout.CENTER);
        JPanel botoes = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        botoes.add(iniciar);
        botoes.add(parar);
        botoes.add(estado);
        topo.add(botoes, BorderLayout.SOUTH);
        raiz.add(topo, BorderLayout.NORTH);
        raiz.add(criarMenu(), BorderLayout.WEST);
        registros.setEditable(false);
        registros.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        raiz.add(criarPainelMensagens(), BorderLayout.CENTER);
        raiz.add(
                new JLabel(
                        "Os clientes conectam pelo IP deste computador e pela porta acima. Use a"
                                + " janela Cliente para login, cadastros e reservas."),
                BorderLayout.SOUTH);
        controles(true);
        iniciar.addActionListener(e -> iniciar());
        parar.addActionListener(e -> parar(false));
        escolher.addActionListener(e -> escolherBanco());
        addWindowListener(
                new WindowAdapter() {
                    @Override
                    public void windowClosing(WindowEvent e) {
                        parar(true);
                    }
                });
    }

    private static JPanel criarPainelItensEP3() {
        JPanel painel = new JPanel(new BorderLayout(10, 12));
        painel.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));
        JLabel titulo = new JLabel("Itens da avaliação • EP3 • Servidor");
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 22f));
        painel.add(titulo, BorderLayout.NORTH);
        JPanel itens = new JPanel();
        itens.setLayout(new BoxLayout(itens, BoxLayout.Y_AXIS));
        String[][] referencias = {
            {
                "g",
                "Interface gráfica no servidor",
                "Controles, configurações, tabelas e mensagens nesta janela."
            },
            {
                "h",
                "Lista de usuários logados sempre atualizada",
                "Abra a aba h) Usuários logados ou a opção 10 do menu."
            },
            {
                "i",
                "Evitar reservas duplicadas simultâneas",
                "Duas reservas da mesma sala no mesmo período: uma é aceita e a outra recebe"
                        + " conflito 409."
            },
            {
                "j",
                "Consultar disponibilidade: sala, dia e horários vagos",
                "Consulte pelo cliente. As mensagens da consulta aparecem identificadas com o item"
                        + " j)."
            },
            {
                "k",
                "Recuperar as reservas do usuário e consultar por ID",
                "Consulte pelo cliente. Acompanhe as respostas k) e a aba Reservas."
            },
            {
                "l",
                "Criar reserva: sala, dia, horário, assunto e participantes",
                "Reserve pelo cliente. Acompanhe as mensagens l) e a nova linha na aba Reservas."
            },
            {
                "m",
                "Atualizar reserva ou liberar parte do horário",
                "Altere pelo cliente. Acompanhe as mensagens m) e os dados atualizados na aba"
                        + " Reservas."
            },
            {
                "n",
                "Cancelar uma reserva ativa",
                "Cancele pelo cliente. Acompanhe as mensagens n) e a remoção da reserva."
            }
        };
        for (String[] item : referencias) {
            JPanel linha = new JPanel(new BorderLayout());
            linha.setBorder(
                    BorderFactory.createCompoundBorder(
                            BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(0xD9DEE5)),
                            BorderFactory.createEmptyBorder(9, 10, 9, 10)));
            linha.setMaximumSize(new Dimension(Integer.MAX_VALUE, 76));
            linha.add(
                    new JLabel(
                            "<html><b>"
                                    + item[0]
                                    + ") "
                                    + item[1]
                                    + "</b><br>"
                                    + item[2]
                                    + "</html>"),
                    BorderLayout.CENTER);
            itens.add(linha);
        }
        itens.add(Box.createVerticalGlue());
        JScrollPane rolagem = new JScrollPane(itens);
        rolagem.setBorder(BorderFactory.createEmptyBorder());
        rolagem.getVerticalScrollBar().setUnitIncrement(24);
        painel.add(rolagem, BorderLayout.CENTER);
        painel.add(
                new JLabel(
                        "As letras correspondem ao checklist da avaliação EP3. As solicitações dos"
                                + " usuários são feitas pelo cliente."),
                BorderLayout.SOUTH);
        return painel;
    }

    private static javax.swing.table.DefaultTableModel modeloTabela(String... colunas) {
        return new javax.swing.table.DefaultTableModel(colunas, 0) {
            @Override
            public boolean isCellEditable(int linha, int coluna) {
                return false;
            }
        };
    }

    private void configurarTabelaServidor(
            JPanel painel,
            javax.swing.table.DefaultTableModel modelo,
            JLabel resumo,
            String ajuda) {
        painel.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));
        JTable tabela = new JTable(modelo);
        tabela.setRowHeight(28);
        tabela.setAutoCreateRowSorter(true);
        tabela.setFillsViewportHeight(true);
        tabela.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        for (int i = 0; i < tabela.getColumnCount(); i++)
            tabela.getColumnModel().getColumn(i).setPreferredWidth(i == 2 || i == 7 ? 170 : 140);
        painel.add(resumo, BorderLayout.NORTH);
        painel.add(new JScrollPane(tabela), BorderLayout.CENTER);
        painel.add(new JLabel(ajuda), BorderLayout.SOUTH);
    }

    @Override
    public void dispose() {
        busca.close();
        Process atual = processo;
        if (atual != null && atual.isAlive()) atual.destroy();
        try {
            Runtime.getRuntime().removeShutdownHook(encerramento);
        } catch (IllegalStateException ignored) {
        }
        super.dispose();
    }

    private JComponent criarPainelMensagens() {
        JPanel painel = new JPanel(new BorderLayout(8, 8));
        painel.add(
                busca.criarBarraBusca(
                        getRootPane(), this::abrirBusca, () -> paineis.setSelectedIndex(0)),
                BorderLayout.NORTH);
        painel.add(new JScrollPane(registros), BorderLayout.CENTER);
        return painel;
    }

    private JComponent criarMenu() {
        JPanel painel = new JPanel();
        painel.setLayout(new BoxLayout(painel, BoxLayout.Y_AXIS));
        painel.setPreferredSize(new Dimension(290, 400));
        JLabel titulo = new JLabel("MENU DO SERVIDOR");
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD));
        painel.add(titulo);
        painel.add(Box.createVerticalStrut(12));
        adicionarOpcao(
                painel,
                1,
                "Configurar porta",
                () -> {
                    porta.requestFocusInWindow();
                    porta.selectAll();
                });
        adicionarOpcao(painel, 2, "Escolher banco de dados", this::escolherBanco);
        adicionarOpcao(painel, 3, "Iniciar servidor", this::iniciar);
        adicionarOpcao(painel, 4, "Parar servidor", () -> parar(false));
        adicionarOpcao(
                painel,
                5,
                "Ver registros",
                () -> {
                    registros.requestFocusInWindow();
                    registros.setCaretPosition(registros.getDocument().getLength());
                });
        adicionarOpcao(painel, 6, "Limpar registros da tela", () -> registros.setText(""));
        adicionarOpcao(
                painel,
                7,
                "Listar usuários cadastrados",
                () -> paineis.setSelectedComponent(painelCadastros));
        adicionarOpcao(painel, 8, "Listar salas", () -> paineis.setSelectedComponent(painelSalas));
        adicionarOpcao(painel, 9, "Buscar mensagens (Ctrl+F)", this::abrirBusca);
        adicionarOpcao(
                painel,
                10,
                "h) Usuários logados (ao vivo)",
                () -> paineis.setSelectedComponent(painelLogados));
        adicionarOpcao(
                painel, 11, "Listar reservas", () -> paineis.setSelectedComponent(painelReservas));
        JButton itensEP3 = new JButton("EP3 - Itens da avaliação (g–n)");
        itensEP3.setAlignmentX(LEFT_ALIGNMENT);
        itensEP3.setHorizontalAlignment(SwingConstants.LEFT);
        itensEP3.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        itensEP3.addActionListener(e -> paineis.setSelectedComponent(painelItensEP3));
        painel.add(itensEP3);
        painel.add(Box.createVerticalStrut(12));
        adicionarOpcao(painel, 0, "Encerrar o servidor", () -> parar(true));
        painel.add(Box.createVerticalGlue());
        return painel;
    }

    private void adicionarOpcao(JPanel painel, int numero, String nome, Runnable acao) {
        JButton botao = new JButton(numero + " - " + nome);
        botao.setHorizontalAlignment(SwingConstants.LEFT);
        botao.setAlignmentX(LEFT_ALIGNMENT);
        botao.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        botao.addActionListener(e -> acao.run());
        menuOpcoes.put(numero, botao);
        painel.add(botao);
        painel.add(Box.createVerticalStrut(5));
    }

    private void escolherBanco() {
        JFileChooser seletor = new JFileChooser();
        seletor.setSelectedFile(new File(banco.getText()));
        if (seletor.showSaveDialog(this) == JFileChooser.APPROVE_OPTION)
            banco.setText(seletor.getSelectedFile().getAbsolutePath());
    }

    private void iniciar() {
        if (iniciando || parando || processo != null) return;
        int numero;
        try {
            numero = Integer.parseInt(porta.getText().trim());
            if (numero < 1 || numero > 65535) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            estado.setText("Informe uma porta de 1 a 65535.");
            return;
        }
        if (banco.getText().isBlank()) {
            estado.setText("Informe o arquivo do banco de dados.");
            return;
        }
        String arquivoBanco = new File(banco.getText().trim()).getAbsolutePath();
        List<String> comando = comandoServidor(numero, arquivoBanco, ProcessHandle.current().pid());
        registros.setText("");
        modeloLogados.setRowCount(0);
        resumoLogados.setText("Iniciando servidor...");
        modeloCadastros.setRowCount(0);
        resumoCadastros.setText("Carregando os usuários cadastrados...");
        modeloSalas.setRowCount(0);
        resumoSalas.setText("Carregando as salas...");
        modeloReservas.setRowCount(0);
        resumoReservas.setText("Carregando as reservas...");
        iniciando = true;
        pronto = false;
        falhaInicializacao = null;
        fecharAoEncerrar = false;
        controles(false);
        estado.setText("Iniciando servidor...");
        new SwingWorker<Process, Void>() {
            @Override
            protected Process doInBackground() throws IOException {
                // A verificacao antecipa a mensagem; o bind real do filho tambem trata corridas.
                try (ServerSocket teste = new ServerSocket()) {
                    teste.bind(new InetSocketAddress(numero));
                }
                return new ProcessBuilder(comando).redirectErrorStream(true).start();
            }

            @Override
            protected void done() {
                try {
                    processo = get();
                    acompanhar(processo, numero);
                    controles(false);
                } catch (Exception e) {
                    iniciando = false;
                    Throwable causa =
                            e instanceof java.util.concurrent.ExecutionException ? e.getCause() : e;
                    String aviso =
                            causa instanceof BindException
                                    ? portaOcupada(numero)
                                    : "Falha ao iniciar: " + causa.getMessage();
                    estado.setText(aviso);
                    estado.setToolTipText(aviso);
                    registros.append(aviso + "\n");
                    controles(true);
                }
            }
        }.execute();
    }

    private String portaOcupada(int numero) {
        return "A porta "
                + numero
                + " já está em uso. Use o servidor aberto ou escolha outra porta.";
    }

    private void acompanhar(Process atual, int numero) {
        new SwingWorker<Integer, String>() {
            @Override
            protected Integer doInBackground() throws Exception {
                try (BufferedReader leitor =
                        new BufferedReader(
                                new InputStreamReader(
                                        atual.getInputStream(), StandardCharsets.UTF_8))) {
                    String linha;
                    while ((linha = leitor.readLine()) != null) publish(linha);
                }
                return atual.waitFor();
            }

            @Override
            protected void process(List<String> linhas) {
                if (processo != atual) return;
                for (String linha : linhas) {
                    if (linha.startsWith(PREFIXO_SALAS)) {
                        atualizarTabelaLocal(modeloSalas, linha.substring(PREFIXO_SALAS.length()));
                        resumoSalas.setText(
                                modeloSalas.getRowCount()
                                        + " sala(s) neste servidor • atualização automática");
                        continue;
                    }
                    if (linha.startsWith(PREFIXO_RESERVAS)) {
                        atualizarTabelaLocal(
                                modeloReservas, linha.substring(PREFIXO_RESERVAS.length()));
                        resumoReservas.setText(
                                modeloReservas.getRowCount()
                                        + " reserva(s) neste servidor • atualização automática");
                        continue;
                    }
                    if (linha.startsWith(PREFIXO_CADASTRADOS)) {
                        atualizarListaUsuarios(
                                modeloCadastros, linha.substring(PREFIXO_CADASTRADOS.length()));
                        resumoCadastros.setText(
                                modeloCadastros.getRowCount()
                                        + " usuário(s) cadastrado(s) neste servidor • atualização"
                                        + " automática");
                        continue;
                    }
                    if (linha.startsWith(PREFIXO_LOGADOS)) {
                        atualizarListaUsuarios(
                                modeloLogados, linha.substring(PREFIXO_LOGADOS.length()));
                        resumoLogados.setText(
                                modeloLogados.getRowCount()
                                        + " usuário(s) com sessão ativa • atualização automática");
                        continue;
                    }
                    registros.append(linha + "\n");
                    if (iniciando && !parando && linha.equals("SERVIDOR INICIADO")) {
                        iniciando = false;
                        pronto = true;
                        estado.setText("Ativo • porta " + numero);
                        controles(false);
                    } else if (iniciando && linha.equals("ERRO_PORTA")) {
                        falhaInicializacao = portaOcupada(numero);
                    }
                }
                if (registros.getDocument().getLength() > 120000) {
                    try {
                        registros.getDocument().remove(0, 40000);
                    } catch (javax.swing.text.BadLocationException ignored) {
                    }
                }
                if (!busca.ativa()) registros.setCaretPosition(registros.getDocument().getLength());
            }

            @Override
            protected void done() {
                if (processo == atual) {
                    int codigo = -1;
                    try {
                        codigo = get();
                    } catch (Exception ignored) {
                    }
                    String resultado =
                            falhaInicializacao != null
                                    ? falhaInicializacao
                                    : parando
                                            ? "Servidor parado. Porta " + numero + " liberada."
                                            : !pronto
                                                    ? "Não foi possível iniciar o servidor."
                                                            + " Consulte os registros acima."
                                                    : codigo != 0
                                                            ? "Servidor encerrou com erro. Consulte"
                                                                    + " os registros acima."
                                                            : "Servidor encerrado.";
                    processo = null;
                    iniciando = false;
                    parando = false;
                    pronto = false;
                    modeloLogados.setRowCount(0);
                    resumoLogados.setText("Servidor parado • 0 usuários logados");
                    modeloCadastros.setRowCount(0);
                    resumoCadastros.setText(
                            "Inicie o servidor para listar os usuários cadastrados.");
                    modeloSalas.setRowCount(0);
                    resumoSalas.setText("Inicie o servidor para listar as salas.");
                    modeloReservas.setRowCount(0);
                    resumoReservas.setText("Inicie o servidor para listar as reservas.");
                    estado.setText(resultado);
                    estado.setToolTipText(resultado);
                    controles(true);
                    if (fecharAoEncerrar) dispose();
                }
            }
        }.execute();
    }

    private void atualizarListaUsuarios(javax.swing.table.DefaultTableModel modelo, String lista) {
        modelo.setRowCount(0);
        if (!lista.isEmpty())
            for (String registro : lista.split(";")) {
                String[] campos = registro.split("\t", -1);
                if (campos.length != modelo.getColumnCount()) continue;
                campos[2] = campos[2].equals("admin") ? "Administrador" : "Usuário";
                modelo.addRow(campos);
            }
    }

    private void atualizarTabelaLocal(javax.swing.table.DefaultTableModel modelo, String lista) {
        modelo.setRowCount(0);
        if (!lista.isEmpty())
            for (String registro : lista.split(";")) {
                String[] campos = registro.split("\t", -1);
                if (campos.length != modelo.getColumnCount()) continue;
                for (int i = 0; i < campos.length; i++)
                    campos[i] =
                            new String(
                                    Base64.getDecoder().decode(campos[i]), StandardCharsets.UTF_8);
                modelo.addRow(campos);
            }
    }

    private void controles(boolean liberado) {
        porta.setEnabled(liberado);
        banco.setEnabled(liberado);
        escolher.setEnabled(liberado);
        iniciar.setEnabled(liberado);
        parar.setEnabled(!liberado && processo != null && !parando);
        for (int opcao : new int[] {1, 2, 3}) menuOpcoes.get(opcao).setEnabled(liberado);
        menuOpcoes.get(4).setEnabled(parar.isEnabled());
        menuOpcoes.get(0).setEnabled(!parando && !(iniciando && processo == null));
    }

    private void parar(boolean fechar) {
        if (parando) return;
        if (iniciando && processo == null) {
            estado.setText("Aguarde a abertura do processo antes de fechar.");
            return;
        }
        if (processo == null) {
            if (fechar) dispose();
            return;
        }
        if (JOptionPane.showConfirmDialog(
                        this,
                        "Parar o servidor e encerrar as conexões dos clientes?",
                        "Parar servidor",
                        JOptionPane.YES_NO_OPTION)
                != JOptionPane.YES_OPTION) return;
        encerrarProcesso(fechar);
    }

    private void encerrarProcesso(boolean fechar) {
        if (processo == null) {
            if (fechar) dispose();
            return;
        }
        Process atual = processo;
        parando = true;
        fecharAoEncerrar = fechar;
        controles(false);
        estado.setText("Parando servidor...");
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                encerrarFilho(atual);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                } catch (Exception e) {
                    parando = false;
                    estado.setText("Não foi possível parar: " + e.getMessage());
                    controles(false);
                }
            }
        }.execute();
    }
}
