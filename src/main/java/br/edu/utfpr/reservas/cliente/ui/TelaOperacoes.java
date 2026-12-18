package br.edu.utfpr.reservas.cliente.ui;

import static br.edu.utfpr.reservas.cliente.apresentacao.FormatacaoCliente.dica;
import static br.edu.utfpr.reservas.cliente.apresentacao.FormatacaoCliente.dicaPreenchimento;
import static br.edu.utfpr.reservas.cliente.apresentacao.FormatacaoCliente.numeroOpcao;
import static br.edu.utfpr.reservas.cliente.apresentacao.FormatacaoCliente.ocultarHorarioLivreIniciado;
import static br.edu.utfpr.reservas.cliente.apresentacao.FormatacaoCliente.rotulo;
import static br.edu.utfpr.reservas.cliente.apresentacao.FormatacaoCliente.texto;
import static br.edu.utfpr.reservas.cliente.apresentacao.FormatacaoCliente.textoExibido;
import static br.edu.utfpr.reservas.cliente.protocolo.ProtocoloCliente.filtroOpcional;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.Insets;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;

/**
 * Formulario e resultados de uma operacao; delega sessao e trabalho de rede ao painel controlador.
 */
final class TelaOperacoes extends JPanel {
    private final PainelCliente painel;
    final JComboBox<Operacao> acoes;
    final JPanel campos = new CamposFormulario();
    final Map<String, JComponent> entradas = new LinkedHashMap<>();
    final JButton executar = new JButton();
    final DefaultTableModel modelo =
            new DefaultTableModel() {
                @Override
                public boolean isCellEditable(int linha, int coluna) {
                    return false;
                }
            };
    final JTable tabela = new JTable(modelo);
    final JLabel contagem = new JLabel("As consultas aparecerão aqui.");
    final DefaultTableModel modeloAgenda =
            new DefaultTableModel() {
                @Override
                public boolean isCellEditable(int linha, int coluna) {
                    return false;
                }
            };
    final JTable tabelaAgenda = new JTable(modeloAgenda);
    final JPanel painelAgenda = new JPanel(new BorderLayout(4, 6));
    final JLabel resumoAgenda = new JLabel("Quem reservou, em quais dias e horários");
    final JSplitPane divisao;
    final JSplitPane dadosEAgenda;
    final java.util.List<JsonObject> linhas = new ArrayList<>();
    JsonObject selecionado;
    String scopeReservas = "mine";
    private int alturaFormularioPreferida = 250;

    TelaOperacoes(PainelCliente painel, Operacao[] operacoes) {
        super(new BorderLayout(10, 10));
        this.painel = painel;
        setBorder(BorderFactory.createEmptyBorder(14, 12, 12, 12));
        acoes = new JComboBox<>(operacoes);
        JPanel superior = new JPanel(new BorderLayout(10, 8));
        superior.setMinimumSize(new Dimension(0, 110));
        JPanel linhaAcao = new JPanel(new BorderLayout(12, 0));
        linhaAcao.add(new JLabel("O que deseja fazer?"), BorderLayout.WEST);
        linhaAcao.add(acoes, BorderLayout.CENTER);
        superior.add(linhaAcao, BorderLayout.NORTH);
        JScrollPane rolagemCampos = new JScrollPane(campos);
        rolagemCampos.setBorder(BorderFactory.createEmptyBorder());
        rolagemCampos.setPreferredSize(new Dimension(700, 290));
        superior.add(rolagemCampos, BorderLayout.CENTER);
        JPanel botoes = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        JButton limpar = new JButton("Limpar formulário");
        botoes.add(executar);
        botoes.add(limpar);
        superior.add(botoes, BorderLayout.SOUTH);
        JPanel inferior = new JPanel(new BorderLayout(4, 6));
        tabela.setRowHeight(28);
        tabela.setAutoCreateRowSorter(true);
        tabela.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabela.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        tabela.setFillsViewportHeight(true);
        tabela.getTableHeader().setReorderingAllowed(false);
        JPanel registrosSalas = new JPanel(new BorderLayout(4, 6));
        registrosSalas.setMinimumSize(new Dimension(0, 105));
        registrosSalas.add(contagem, BorderLayout.NORTH);
        registrosSalas.add(new JScrollPane(tabela), BorderLayout.CENTER);
        tabelaAgenda.setRowHeight(30);
        tabelaAgenda.setAutoCreateRowSorter(true);
        tabelaAgenda.setDefaultRenderer(Object.class, new RenderizadorAgenda());
        tabelaAgenda.getTableHeader().setReorderingAllowed(false);
        tabelaAgenda.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        tabelaAgenda.setFillsViewportHeight(true);
        painelAgenda.add(resumoAgenda, BorderLayout.NORTH);
        painelAgenda.add(new JScrollPane(tabelaAgenda), BorderLayout.CENTER);
        painelAgenda.setMinimumSize(new Dimension(0, 180));
        painelAgenda.setVisible(false);
        dadosEAgenda = new JSplitPane(JSplitPane.VERTICAL_SPLIT, registrosSalas, null);
        dadosEAgenda.setResizeWeight(0.55);
        dadosEAgenda.setDividerSize(0);
        dadosEAgenda.setBorder(BorderFactory.createEmptyBorder());
        inferior.add(dadosEAgenda, BorderLayout.CENTER);
        divisao = new JSplitPane(JSplitPane.VERTICAL_SPLIT, superior, inferior);
        divisao.setResizeWeight(0.0);
        divisao.setBorder(BorderFactory.createEmptyBorder());
        addComponentListener(
                new java.awt.event.ComponentAdapter() {
                    @Override
                    public void componentResized(java.awt.event.ComponentEvent e) {
                        ajustarAlturaFormulario(false);
                    }
                });
        add(divisao, BorderLayout.CENTER);
        acoes.addActionListener(
                e -> {
                    formulario();
                    painel.atualizarControles();
                    if (operacao().op().equals("check_availability")
                            && painel.abas.getSelectedComponent() == this) enviar();
                });
        limpar.addActionListener(
                e -> {
                    selecionado = null;
                    formulario();
                    painel.atualizarControles();
                });
        executar.addActionListener(e -> enviar());
        tabela.getSelectionModel()
                .addListSelectionListener(
                        e -> {
                            if (e.getValueIsAdjusting()) return;
                            int linha = tabela.getSelectedRow();
                            if (linha < 0) {
                                selecionado = null;
                                return;
                            }
                            int indice = tabela.convertRowIndexToModel(linha);
                            if (indice >= 0 && indice < linhas.size()) {
                                selecionado = linhas.get(indice);
                                carregarSelecionado();
                            }
                        });
        formulario();
    }

    Operacao operacao() {
        return (Operacao) acoes.getSelectedItem();
    }

    void formulario() {
        campos.removeAll();
        entradas.clear();
        Operacao acao = operacao();
        boolean disponibilidade = acao.op().equals("check_availability");
        if (!Set.of("read_room", "check_availability").contains(acao.op()))
            painelAgenda.setVisible(false);
        atualizarExibicaoResultados();
        boolean dicasVisiveis = numeroOpcao(acao.op()) >= 11;
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 8);
        c.anchor = GridBagConstraints.WEST;
        c.gridx = 0;
        c.gridy = 0;
        c.gridwidth = 4;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        JTextArea ajuda = new JTextArea(acao.ajuda());
        ajuda.setEditable(false);
        ajuda.setLineWrap(true);
        ajuda.setWrapStyleWord(true);
        int linhasAjuda = 3;
        ajuda.setFont(getFont());
        ajuda.setBackground(getBackground());
        ajuda.setRows(linhasAjuda);
        campos.add(ajuda, c);
        c.gridwidth = 1;
        c.weightx = 0;
        int i = 0;
        if (!acao.campos().isEmpty())
            for (String chave : acao.campos().split(",")) {
                c.gridy = 1 + (i / 2) * (dicasVisiveis ? 2 : 1);
                c.gridx = (i % 2) * 2;
                c.weightx = 0;
                JLabel rotulo =
                        new JLabel(
                                acao.op().equals("read_room") && chave.equals("room_id")
                                        ? "ID da sala (opcional)"
                                        : rotulo(chave));
                campos.add(rotulo, c);
                JComponent entrada;
                if (chave.equals("password")) entrada = new JPasswordField(18);
                else if (chave.equals("role"))
                    entrada = new JComboBox<>(new String[] {"Manter atual", "user", "admin"});
                else if (chave.equals("room_status"))
                    entrada =
                            new JComboBox<>(
                                    new String[] {
                                        "Manter atual", "Livre para reservas", "Indisponível"
                                    });
                else if (chave.equals("scope"))
                    entrada = new JComboBox<>(new String[] {"Minhas reservas", "Todas (ADM)"});
                else if (chave.equals("slots")) entrada = new SeletorSlots();
                else if (chave.equals("start_time") || chave.equals("end_time"))
                    entrada =
                            SeletoresHorario.seletorHorario(chave.equals("start_time"), acao.op());
                else entrada = new JTextField(18);
                entrada.setToolTipText(dica(chave));
                rotulo.setLabelFor(entrada);
                entradas.put(chave, entrada);
                c.gridx++;
                c.weightx = 1;
                campos.add(entrada, c);
                if (dicasVisiveis) {
                    String orientacao = dicaPreenchimento(chave, acao.op());
                    JTextArea dica = new JTextArea(orientacao, 3, 1);
                    dica.setEditable(false);
                    dica.setFocusable(false);
                    dica.setLineWrap(true);
                    dica.setWrapStyleWord(true);
                    dica.setFont(getFont().deriveFont(12f));
                    dica.setBackground(campos.getBackground());
                    entrada.setToolTipText(dica(chave) + " " + orientacao.replace('\n', ' '));
                    entrada.getAccessibleContext().setAccessibleDescription(orientacao);
                    c.gridy++;
                    c.gridx = (i % 2) * 2;
                    c.gridwidth = 2;
                    campos.add(dica, c);
                    c.gridwidth = 1;
                }
                i++;
            }
        carregarSelecionado();
        if (disponibilidade)
            preencher(
                    "date",
                    java.time.LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")).toString());
        if (entradas.containsKey("scope")) preencher("scope", scopeReservas);
        c.gridy = 1 + ((i + 1) / 2) * (dicasVisiveis ? 2 : 1);
        c.gridx = 0;
        c.gridwidth = 4;
        c.weightx = 0;
        c.weighty = 1;
        campos.add(Box.createVerticalGlue(), c);
        int alturaFormulario = 155 + ((i + 1) / 2) * (dicasVisiveis ? 92 : 36);
        alturaFormularioPreferida = disponibilidade ? 190 : alturaFormulario;
        ajustarAlturaFormulario(true);
        executar.setText(disponibilidade ? "Atualizar disponibilidade" : acao.nome());
        campos.revalidate();
        campos.repaint();
    }

    private int alturaMinimaRegistros() {
        int linhasVisiveis = Math.max(1, Math.min(3, modelo.getRowCount()));
        return Math.max(
                105,
                contagem.getPreferredSize().height
                        + tabela.getTableHeader().getPreferredSize().height
                        + linhasVisiveis * tabela.getRowHeight()
                        + Math.max(16, UIManager.getInt("ScrollBar.width"))
                        + 12);
    }

    private void atualizarExibicaoResultados() {
        boolean temAgenda = painelAgenda.isVisible();
        boolean apenasAgenda = operacao().op().equals("check_availability");
        dadosEAgenda.getTopComponent().setVisible(!apenasAgenda);
        dadosEAgenda.getTopComponent().setMinimumSize(new Dimension(0, alturaMinimaRegistros()));
        // Uma agenda oculta deve sair da divisao para a tabela ocupar toda a area de resultados.
        dadosEAgenda.setBottomComponent(temAgenda ? painelAgenda : null);
        dadosEAgenda.setDividerSize(temAgenda && !apenasAgenda ? 6 : 0);
        if (temAgenda) dadosEAgenda.setDividerLocation(apenasAgenda ? 0 : alturaMinimaRegistros());
        ajustarAlturaFormulario(false);
        revalidate();
        repaint();
    }

    private void ajustarAlturaFormulario(boolean usarPreferencia) {
        SwingUtilities.invokeLater(
                () -> {
                    if (divisao.getHeight() <= 0) return;
                    boolean apenasAgenda = operacao().op().equals("check_availability");
                    int minimoResultados =
                            painelAgenda.isVisible()
                                    ? apenasAgenda ? 180 : alturaMinimaRegistros() + 186
                                    : Math.max(170, alturaMinimaRegistros());
                    divisao.getBottomComponent().setMinimumSize(new Dimension(0, minimoResultados));
                    int maximoFormulario =
                            Math.max(
                                    110,
                                    divisao.getHeight()
                                            - minimoResultados
                                            - divisao.getDividerSize());
                    int alturaAtual =
                            usarPreferencia || divisao.getDividerLocation() < 0
                                    ? alturaFormularioPreferida
                                    : divisao.getDividerLocation();
                    divisao.setDividerLocation(
                            Math.max(110, Math.min(alturaAtual, maximoFormulario)));
                });
    }

    private void carregarSelecionado() {
        if (selecionado == null) return;
        if (entradas.containsKey("room_id")
                && selecionado.has("room_id")
                && !operacao().op().equals("update_reservation"))
            preencher("room_id", texto(selecionado, "room_id"));
        if (entradas.containsKey("reservation_id") && selecionado.has("reservation_id"))
            preencher("reservation_id", texto(selecionado, "reservation_id"));
        if (entradas.containsKey("target_user") && selecionado.has("user"))
            preencher("target_user", texto(selecionado, "user"));
        if (operacao().op().equals("update_room"))
            for (String chave : entradas.keySet())
                if (selecionado.has(chave)) preencher(chave, texto(selecionado, chave));
    }

    void preencher(String chave, String valor) {
        JComponent entrada = entradas.get(chave);
        if (entrada instanceof SeletorSlots slots) slots.definir(valor);
        else if (entrada instanceof JTextField texto) texto.setText(valor);
        else if (entrada instanceof JComboBox<?> combo) {
            if (chave.equals("start_time") || chave.equals("end_time")) {
                combo.setSelectedIndex(0);
                for (int i = 0; i < combo.getItemCount(); i++)
                    if (((OpcaoHorario) combo.getItemAt(i)).hora().equals(valor)) {
                        combo.setSelectedIndex(i);
                        break;
                    }
            } else if (chave.equals("room_status"))
                combo.setSelectedIndex(
                        valor.equals("active") ? 1 : valor.equals("inactive") ? 2 : 0);
            else if (chave.equals("scope")) combo.setSelectedIndex(valor.equals("all") ? 1 : 0);
            else combo.setSelectedIndex(valor.equals("user") ? 1 : valor.equals("admin") ? 2 : 0);
        }
    }

    String entrada(String chave) {
        JComponent componente = entradas.get(chave);
        if (componente instanceof SeletorSlots slots) return slots.valor();
        if (componente instanceof JPasswordField senha) return new String(senha.getPassword());
        if (componente instanceof JTextField texto) return texto.getText().trim();
        if (componente instanceof JComboBox<?> combo) {
            if (chave.equals("scope")) return combo.getSelectedIndex() == 1 ? "all" : "mine";
            if (combo.getSelectedIndex() == 0) return "";
            if (combo.getSelectedItem() instanceof OpcaoHorario horario) return horario.hora();
            if (chave.equals("room_status"))
                return combo.getSelectedIndex() == 1 ? "active" : "inactive";
            return combo.getSelectedItem().toString();
        }
        return "";
    }

    void enviar() {
        if (painel.ocupado || painel.conexao == null || !painel.permitido(operacao().op())) return;
        boolean disponibilidade = operacao().op().equals("check_availability");
        String op = disponibilidade ? "read_room" : operacao().op();
        if (disponibilidade && entrada("date").isEmpty())
            preencher(
                    "date",
                    java.time.LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")).toString());
        JsonObject requisicao = painel.pedido(op);
        if (op.equals("admin_delete_user") && entrada("target_user").isEmpty()) {
            painel.informar(
                    "Selecione um usuário na tabela ou informe o nome atual antes de excluir.",
                    true);
            entradas.get("target_user").requestFocusInWindow();
            return;
        }
        if (op.equals("delete_room") && entrada("room_id").isEmpty()) {
            painel.informar("Selecione uma sala na tabela ou informe o ID antes de excluir.", true);
            entradas.get("room_id").requestFocusInWindow();
            return;
        }
        if (Set.of("read_reservation", "update_reservation", "delete_reservation").contains(op)
                && entrada("reservation_id").isEmpty()) {
            painel.informar("Selecione uma reserva na lista (17) ou informe seu ID.", true);
            entradas.get("reservation_id").requestFocusInWindow();
            return;
        }
        // Uma consulta nova nunca exibe a agenda antiga como se fosse atual.
        painelAgenda.setVisible(false);
        modeloAgenda.setRowCount(0);
        atualizarExibicaoResultados();
        for (String chave : entradas.keySet()) {
            String valor = entrada(chave);
            if (chave.equals("resources") || chave.equals("slots")) {
                JsonArray recursos = new JsonArray();
                if (!valor.isEmpty())
                    for (String recurso : valor.split(",")) recursos.add(recurso.trim());
                requisicao.add(chave, recursos);
            } else if (!(filtroOpcional(op, chave) && valor.isEmpty()))
                requisicao.addProperty(chave, valor);
        }
        if (op.contains("delete")
                && JOptionPane.showConfirmDialog(
                                painel,
                                "Confirmar: "
                                        + operacao().nome().toLowerCase(Locale.ROOT)
                                        + "?\n"
                                        + (entradas.containsKey("reservation_id")
                                                ? "Reserva ID: " + entrada("reservation_id")
                                                : entradas.containsKey("room_id")
                                                        ? "Sala ID: " + entrada("room_id")
                                                        : entradas.containsKey("target_user")
                                                                ? "Usuário: "
                                                                        + entrada("target_user")
                                                                : "Sua conta será excluída.")
                                        + "\nEsta ação não pode ser desfeita.",
                                "Confirmar exclusão",
                                JOptionPane.YES_NO_OPTION,
                                JOptionPane.WARNING_MESSAGE)
                        != JOptionPane.YES_OPTION) return;
        String emailLogin = entrada("email");
        String scopeConsulta = scopeReservas;
        painel.tarefa(
                "Enviando: " + operacao().nome().toLowerCase(Locale.ROOT) + "...",
                () -> {
                    JsonObject resposta = painel.trocar(painel.conexao, requisicao);
                    String status = resposta.get("status").getAsString();
                    if (Set.of("create_reservation", "update_reservation", "delete_reservation")
                                            .contains(op)
                                    && status.startsWith("2")
                            || Set.of(
                                                    "read_reservation",
                                                    "update_reservation",
                                                    "delete_reservation")
                                            .contains(op)
                                    && status.equals("404")) {
                        try {
                            JsonObject consulta = painel.pedido("list_reservations");
                            consulta.addProperty("scope", scopeConsulta);
                            JsonObject lista = painel.trocar(painel.conexao, consulta);
                            if (lista.get("status").getAsString().equals("200"))
                                return new ResultadoAcao(resposta, null, null, lista);
                            return new ResultadoAcao(
                                    resposta,
                                    null,
                                    "Resposta da operação: "
                                            + resposta.get("message").getAsString()
                                            + ". Atualize a lista de reservas (17): "
                                            + lista.get("message").getAsString());
                        } catch (IOException | IllegalStateException | JsonParseException e) {
                            return new ResultadoAcao(
                                    resposta,
                                    null,
                                    "Resposta da operação: "
                                            + resposta.get("message").getAsString()
                                            + ". Consulte a lista de reservas (17) para ver os"
                                            + " dados atuais.");
                        }
                    }
                    if (Set.of("admin_delete_user", "delete_room").contains(op)
                            && Set.of("200", "404")
                                    .contains(resposta.get("status").getAsString())) {
                        try {
                            JsonObject lista =
                                    painel.trocar(
                                            painel.conexao,
                                            painel.pedido(
                                                    op.equals("admin_delete_user")
                                                            ? "admin_list_users"
                                                            : "list_rooms"));
                            if (lista.get("status").getAsString().equals("200"))
                                return new ResultadoAcao(resposta, null, null, lista);
                            return new ResultadoAcao(
                                    resposta,
                                    null,
                                    resposta.get("message").getAsString()
                                            + ". Não foi possível atualizar a lista: "
                                            + lista.get("message").getAsString());
                        } catch (IOException | IllegalStateException | JsonParseException e) {
                            return new ResultadoAcao(
                                    resposta,
                                    null,
                                    resposta.get("message").getAsString()
                                            + ". Não foi possível atualizar a lista; consulte"
                                            + " novamente pela opção de listagem.");
                        }
                    }
                    if (resposta.get("status").getAsString().startsWith("2")
                            && op.equals("admin_update_user")) {
                        try {
                            JsonObject perfil =
                                    painel.trocar(painel.conexao, painel.pedido("read_user"));
                            if (!perfil.get("status").getAsString().equals("200"))
                                return new ResultadoAcao(
                                        resposta,
                                        null,
                                        "Usuário atualizado; perfil da sessão: "
                                                + perfil.get("message").getAsString());
                        } catch (IOException | IllegalStateException | JsonParseException e) {
                            return new ResultadoAcao(
                                    resposta,
                                    null,
                                    "Usuário atualizado; não foi possível atualizar o perfil da"
                                            + " sessão: "
                                            + e.getMessage());
                        }
                    }
                    if (resposta.get("status").getAsString().startsWith("2")
                            && op.equals("read_room")
                            && requisicao.has("date"))
                        return new ResultadoAcao(resposta, resposta, null);
                    return new ResultadoAcao(resposta, null, null);
                },
                resultado -> {
                    JsonObject resposta = resultado.resposta();
                    boolean sucesso = resposta.get("status").getAsString().startsWith("2");
                    painel.informar(
                            resposta.get("status").getAsString()
                                    + " • "
                                    + resposta.get("message").getAsString(),
                            !sucesso);
                    if (painel.token == null && !op.equals("register") && !op.equals("login")) {
                        painel.limparSessao();
                        return;
                    }
                    if (op.endsWith("_reservation") && resultado.listaAtualizada() != null) {
                        mostrarResultado(resultado.listaAtualizada(), "list_reservations");
                        if (op.equals("create_reservation") && sucesso) {
                            String id = resposta.get("reservation_id").getAsString();
                            selecionarReserva(id);
                            contagem.setText(
                                    "Reserva criada • ID: "
                                            + id
                                            + ". Lista de reservas atualizada.");
                        } else if (op.equals("update_reservation") && sucesso)
                            selecionarReserva(requisicao.get("reservation_id").getAsString());
                        else if (op.equals("delete_reservation") && sucesso)
                            preencher("reservation_id", "");
                        return;
                    }
                    if (Set.of("admin_delete_user", "delete_room").contains(op)
                            && Set.of("200", "404")
                                    .contains(resposta.get("status").getAsString())) {
                        if (resultado.listaAtualizada() != null) {
                            mostrarResultado(
                                    resultado.listaAtualizada(),
                                    op.equals("admin_delete_user")
                                            ? "admin_list_users"
                                            : "list_rooms");
                            contagem.setText(
                                    resposta.get("message").getAsString()
                                            + ". Lista atualizada: "
                                            + linhas.size()
                                            + " registro(s).");
                        } else limparResultado();
                        preencher(op.equals("admin_delete_user") ? "target_user" : "room_id", "");
                        if (resultado.avisoAgenda() != null)
                            painel.informar(resultado.avisoAgenda(), true);
                        return;
                    }
                    if (!sucesso) {
                        if (resposta.get("status").getAsString().equals("409")
                                && Set.of("create_reservation", "update_reservation").contains(op))
                            painel.informar(
                                    resposta.get("message").getAsString()
                                            + ". Consulte a disponibilidade (16) e escolha outro"
                                            + " horário.",
                                    true);
                        if (resultado.avisoAgenda() != null)
                            painel.informar(resultado.avisoAgenda(), true);
                        return;
                    }
                    if (op.equals("list_reservations"))
                        scopeReservas =
                                requisicao.has("scope")
                                        ? requisicao.get("scope").getAsString()
                                        : "mine";
                    for (JComponent campo : entradas.values())
                        if (campo instanceof JPasswordField senha) senha.setText("");
                    mostrarResultado(resposta, op);
                    if (resultado.agenda() != null) mostrarAgenda(resultado.agenda());
                    if (resultado.avisoAgenda() != null)
                        painel.informar(resultado.avisoAgenda(), true);
                    if (op.equals("create_room") && resposta.has("room_id")) {
                        selecionado = requisicao.deepCopy();
                        selecionado.addProperty("room_id", resposta.get("room_id").getAsString());
                        contagem.setText(
                                "Sala cadastrada. ID: "
                                        + resposta.get("room_id").getAsString()
                                        + ". Use Consultar ou Atualizar para ver seus dados.");
                    }
                    if (op.equals("create_reservation") && resposta.has("reservation_id")) {
                        selecionado = requisicao.deepCopy();
                        selecionado.addProperty(
                                "reservation_id", resposta.get("reservation_id").getAsString());
                        contagem.setText(
                                "Reserva criada • ID: "
                                        + resposta.get("reservation_id").getAsString()
                                        + ". Use Consultar reserva (18) ou Listar (17).");
                    }
                    if (op.equals("login")) {
                        painel.email = emailLogin;
                        // Um novo login abre uma consulta, sem repetir a ultima acao da conta
                        // anterior.
                        painel.telas.get(2).acoes.setSelectedIndex(0);
                        if (painel.abas.getSelectedComponent() != painel.painelMensagens)
                            painel.abas.setSelectedIndex(2);
                    } else if (op.equals("register")) {
                        acoes.setSelectedIndex(0);
                        preencher("email", emailLogin);
                        painel.informar("Conta criada. Entre com seu e-mail e senha.", false);
                    }
                });
    }

    private void selecionarReserva(String id) {
        for (int i = 0; i < linhas.size(); i++)
            if (id.equals(texto(linhas.get(i), "reservation_id"))) {
                int linha = tabela.convertRowIndexToView(i);
                if (linha >= 0) tabela.setRowSelectionInterval(linha, linha);
                return;
            }
    }

    void limparResultado() {
        selecionado = null;
        linhas.clear();
        modelo.setRowCount(0);
        modelo.setColumnCount(0);
        modeloAgenda.setRowCount(0);
        painelAgenda.setVisible(false);
        contagem.setText("As consultas aparecerão aqui.");
        atualizarExibicaoResultados();
    }

    void mostrarAgenda(JsonObject resposta) {
        if (resposta.has("agenda") || resposta.has("rooms")) {
            boolean todas = resposta.has("rooms");
            String[] titulos =
                    todas
                            ? new String[] {
                                "ID da sala",
                                "Sala",
                                "Horário",
                                "Início",
                                "Fim",
                                "Situação",
                                "Reservado por",
                                "Reserva"
                            }
                            : new String[] {
                                "Horário", "Início", "Fim", "Situação", "Reservado por", "Reserva"
                            };
            modeloAgenda.setRowCount(0);
            modeloAgenda.setColumnCount(0);
            for (String titulo : titulos) modeloAgenda.addColumn(titulo);
            if (resposta.get("rooms") instanceof JsonArray salas) {
                for (JsonElement sala : salas)
                    if (sala instanceof JsonObject ficha) adicionarHorarios(resposta, ficha, true);
            } else adicionarHorarios(resposta, resposta, false);
            int[] larguras =
                    todas
                            ? new int[] {80, 165, 70, 75, 75, 120, 135, 80}
                            : new int[] {70, 75, 75, 120, 135, 80};
            for (int i = 0; i < larguras.length; i++)
                tabelaAgenda.getColumnModel().getColumn(i).setPreferredWidth(larguras[i]);
            resumoAgenda.setText(
                    "<html>Agenda de "
                            + texto(resposta, "date")
                            + " • "
                            + modeloAgenda.getRowCount()
                            + " horário(s).<br><span style='color:#17552C'>Verde: livre</span> •"
                            + " <span style='color:#842626'>Vermelho: ocupado</span> • <span"
                            + " style='color:#475569'>Cinza: indisponível</span><br>Horários livres"
                            + " já iniciados de hoje são ocultados. "
                            + (modeloAgenda.getRowCount() == 0
                                    ? "Nenhum horário disponível para exibir nesta consulta."
                                    : "Consulte novamente para atualizar a agenda.")
                            + "</html>");
            painelAgenda.setVisible(true);
            atualizarExibicaoResultados();
            return;
        }
    }

    private void adicionarHorarios(JsonObject resposta, JsonObject sala, boolean incluirSala) {
        if (!(sala.get("agenda") instanceof JsonArray horarios)) return;
        for (JsonElement elemento : horarios)
            if (elemento instanceof JsonObject horario) {
                if (ocultarHorarioLivreIniciado(resposta, horario)) continue;
                String situacao =
                        texto(horario, "slot_status").equals("livre")
                                ? "Livre"
                                : texto(horario, "user").isEmpty() ? "Indisponível" : "Ocupado";
                java.util.List<String> celulas = new ArrayList<>();
                if (incluirSala) {
                    celulas.add(texto(sala, "room_id"));
                    celulas.add(texto(sala, "name"));
                }
                celulas.addAll(
                        java.util.List.of(
                                texto(horario, "slot"),
                                texto(horario, "start_time"),
                                texto(horario, "end_time"),
                                situacao,
                                texto(horario, "user"),
                                texto(horario, "reservation_id")));
                modeloAgenda.addRow(celulas.toArray());
            }
    }

    void mostrarResultado(JsonObject resposta, String op) {
        String lista =
                op.equals("list_rooms") || op.equals("read_room") && resposta.has("rooms")
                        ? "rooms"
                        : op.equals("admin_list_users")
                                ? "users"
                                : op.equals("list_reservations") ? "reservations" : null;
        String[] colunas =
                op.equals("check_availability")
                        ? new String[] {"room_id", "date", "start_time", "end_time", "available"}
                        : op.contains("reservation")
                                ? (op.equals("read_reservation")
                                        ? new String[] {
                                            "reservation_id",
                                            "room_id",
                                            "name",
                                            "user",
                                            "date",
                                            "start_time",
                                            "end_time",
                                            "topic",
                                            "participants",
                                            "created_at"
                                        }
                                        : new String[] {
                                            "reservation_id",
                                            "room_id",
                                            "name",
                                            "user",
                                            "date",
                                            "start_time",
                                            "end_time",
                                            "topic",
                                            "participants"
                                        })
                                : op.contains("room")
                                        ? new String[] {
                                            "room_id",
                                            "name",
                                            "capacity",
                                            "slots",
                                            "available",
                                            "room_status",
                                            "location",
                                            "resources"
                                        }
                                        : new String[] {"user", "email", "role"};
        if (lista == null
                && !Set.of(
                                "read_user",
                                "admin_read_user",
                                "read_room",
                                "read_reservation",
                                "check_availability")
                        .contains(op)) {
            if (!op.equals("register") && !op.equals("login")) {
                limparResultado();
                contagem.setText(
                        resposta.get("message").getAsString()
                                + " Atualize a consulta para ver os dados atuais.");
            }
            return;
        }
        limparResultado();
        for (String coluna : colunas) modelo.addColumn(rotulo(coluna));
        if (lista != null && resposta.get(lista) instanceof JsonArray array) {
            for (JsonElement elemento : array)
                if (elemento instanceof JsonObject objeto) linhas.add(objeto);
        } else linhas.add(resposta);
        for (JsonObject linha : linhas) {
            Object[] celulas = new Object[colunas.length];
            for (int i = 0; i < colunas.length; i++) celulas[i] = textoExibido(linha, colunas[i]);
            modelo.addRow(celulas);
        }
        for (int i = 0; i < tabela.getColumnCount(); i++) {
            String chave = colunas[i];
            int largura =
                    chave.equals("room_id") || chave.equals("reservation_id")
                            ? 80
                            : chave.equals("capacity")
                                    ? 90
                                    : chave.equals("available")
                                            ? 160
                                            : chave.equals("slots")
                                                    ? 340
                                                    : chave.equals("email") ? 240 : 175;
            tabela.getColumnModel().getColumn(i).setPreferredWidth(largura);
        }
        contagem.setText(
                linhas.isEmpty()
                        ? "Nenhum registro encontrado."
                        : linhas.size()
                                + " registro(s) encontrado(s). Role para o lado para ver todas as"
                                + " colunas.");
        if (op.equals("read_reservation")) selecionarReserva(texto(resposta, "reservation_id"));
        atualizarExibicaoResultados();
    }
}
