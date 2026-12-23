# Reserva de Salas

[![Java CI](https://github.com/emanuelHenrique-br/reserva-salas/actions/workflows/ci.yml/badge.svg)](https://github.com/emanuelHenrique-br/reserva-salas/actions/workflows/ci.yml)

Cliente e servidor **Java**, com comunicação **TCP/JSON**, interfaces **Swing** e persistência **SQLite**. Projeto da Entrega 3 de Sistemas Distribuídos da UTFPR.

O cliente conecta ao IP e à porta escolhidos, consulta a agenda e gerencia reservas. O servidor autentica os usuários, aplica permissões, impede conflitos e mostra sessões e operações em tempo real.

## Demonstração visual

### Cliente

![Cliente: consulta de salas e agenda](docs/imagens/cliente.png)

### Servidor

![Servidor: acompanhamento das reservas](docs/imagens/servidor.png)

## Executar

Requisito: **JDK 17 ou superior**. O [Maven Wrapper](https://maven.apache.org/wrapper/) incluído prepara o Maven e baixa as dependências na primeira compilação.

Windows:

```powershell
.\mvnw.cmd verify
java -jar target/reserva-salas.jar servidor
java -jar target/reserva-salas.jar cliente
```

Linux e macOS:

```sh
chmod +x mvnw
./mvnw verify
java -jar target/reserva-salas.jar servidor
java -jar target/reserva-salas.jar cliente
```

Abra cliente e servidor em processos separados. Escolha a porta e o banco no servidor; informe o IP e a mesma porta no cliente. Para testar no próprio computador, use `127.0.0.1`.

Os atalhos **Abrir Servidor.vbs** e **Abrir Cliente.vbs** continuam disponíveis no Windows. Eles usam `Iniciar.java`, que compila os fontes de `src/main/java` com as bibliotecas locais. Se necessário, a primeira abertura prepara as dependências pelo Maven; o log fica em `build/primeira-compilacao.log`.

No VS Code, use **Servidor — interface** ou **Cliente — interface** em Executar e Depurar.

### Terminal

```sh
java -jar target/reserva-salas.jar servidor --terminal --port 20000 --db reservas.db
java -jar target/reserva-salas.jar cliente --terminal
```

Um banco novo recebe o administrador inicial do protocolo: `admin@admin.com`, senha `admin`. Novos cadastros feitos pelo cliente recebem perfil comum.

## Funcionalidades

- Cadastro, login, alteração e exclusão de usuários.
- Administração de usuários e permissões por token.
- Salas com capacidade, recursos e grade semanal UTFPR.
- Agenda por sala ou de todas as salas, com horários livres, ocupados e indisponíveis.
- Criação, consulta por ID, atualização e cancelamento de reservas.
- Troca de sala, data e período com liberação do horário anterior.
- Lista de usuários logados e tabelas do servidor atualizadas automaticamente.
- Exibição e busca das mensagens TCP nas interfaces.
- Persistência e migração dos bancos anteriores.

## Estrutura

```text
src/main/java/br/edu/utfpr/reservas/
├── Aplicacao.java            # Entrada do JAR
├── comum/                   # JSON, enquadramento, calendário e aparência
├── cliente/
│   ├── ClienteApp.java      # Inicialização
│   ├── rede/                # Conexão e reconexão
│   ├── protocolo/           # Pedidos, respostas e sessão
│   ├── apresentacao/        # Rótulos, dicas e formatação
│   ├── terminal/            # Menu, formulários e resultados textuais
│   └── ui/                  # Janela, navegação e componentes Swing
└── servidor/
    ├── ServidorApp.java     # Inicialização e aceitação de conexões
    ├── rede/                # Atendimento TCP e processo filho
    ├── protocolo/           # Validação e coordenação das transações
    ├── servico/             # Regras de usuários, salas e reservas
    ├── persistencia/        # Esquema, migrações, SQL e histórico
    ├── seguranca/           # Hashes de senha e tokens
    └── ui/                  # Janela administrativa
src/test/java/               # Testes e integração com SQLite temporário
```

```mermaid
flowchart LR
    UI[Interface ou terminal] --> CP[ProtocoloCliente]
    CP --> TCP[ConexaoCliente / TCP]
    TCP --> TC[TratadorCliente]
    TC --> PR[ProcessadorRequisicoes]
    PR --> VA[ValidadorRequisicoes]
    PR --> SE[Serviços de domínio]
    SE --> DB[(SQLite)]
    PR --> HI[Histórico e monitor]
```

O processador recebe seu banco e monitor explicitamente. Os serviços usam a conexão da transação do pedido; a ordem de validação e a proteção contra conflito permanecem no servidor. A interface do cliente usa o calendário compartilhado, sem depender da implementação do servidor.

Gson e SQLite são dependências normais do build. A aplicação usa a API de Gson diretamente, substituindo os adaptadores reflexivos duplicados.

### Onde alterar

| Alteração | Classes principais |
|---|---|
| Nova operação e ordem de validação | `ProcessadorRequisicoes`, `ValidadorRequisicoes` |
| Reservas e transferência de sala | `ReservaService`, `DisponibilidadeService` |
| Cadastro de salas | `SalaService` |
| Contas e permissões | `UsuarioService`, `Seguranca` |
| Esquema e migrações | `BancoDados` |
| Campos e textos dos formulários | `CatalogoOperacoes`, `FormatacaoCliente` |
| Layout e grade de horários | Componentes de `cliente/ui` |
| Reconexão e leitura das mensagens | `ConexaoCliente`, `TransporteJson` |

## Compatibilidade

Mantém o contrato **2.11.0** do [protocolo da entrega](https://pedrosalvatori.github.io/protocolo-reserva-salas/): TCP, UTF-8, um JSON por linha com LF, requisições de até 8192 bytes e listagens sem esse limite nas respostas.

A opção **13** consulta uma sala ou todas, com ID e data opcionais. A opção **16** abre a agenda de todas as salas para hoje e permite mudar a data. Ambas enviam `read_room`; o servidor também implementa `check_availability` para um período específico.

## Testes

```sh
./mvnw verify
```

No Windows, use `.\mvnw.cmd verify`. Os testes usam bancos temporários e verificam UTF-8, limites das mensagens, sessão do cliente, concorrência, permissões, transferência de reservas, persistência e migração da grade antiga.

Durante a refatoração também passaram **107 testes externos do protocolo**, sem falhas ou casos pulados, e **105 verificações pelas interfaces Swing**. São registros da validação desta mudança; o testador externo é mantido no [repositório do protocolo](https://github.com/pedrosalvatori/protocolo-reserva-salas).

O workflow de CI executa o build e os testes com Java 17 e 21 em pushes e pull requests.

## Dados locais

O banco, os arquivos de senhas, as bibliotecas baixadas, os ZIPs, backups e saídas de compilação ficam fora do Git. O servidor usa o banco escolhido na interface ou na opção `--db`. Os cadastros preparados para uma demonstração pertencem a esse banco local.

## Evolução

A divisão permite alterar interface, transporte e regras com menor impacto entre partes. A proteção transacional da entrega foi preservada, incluindo serialização das operações e bloqueios por sala.

SQLite continua sendo o armazenamento de uma instância. Para várias instâncias escrevendo nos mesmos dados, a evolução envolve um banco de servidor e proteção de conflitos também nesse banco. Esta refatoração prepara as responsabilidades do código para essa evolução; não implementa várias réplicas do servidor.
