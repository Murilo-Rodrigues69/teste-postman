# Relatorio de Testes da API

## Escopo

Foi implementada uma API HTTP local com os endpoints abaixo:

- `POST /calculadora/divisao`
- `POST /calculadora/multiplicacao`
- `GET|POST /usuarios`
- `GET /produtos`
- `GET /status`

Arquivos principais:

- `src/main/java/org/example/ApiServer.java`
- `src/main/java/org/example/Main.java`
- `src/test/java/org/example/ApiServerTest.java`
- `postman/Teste_API.postman_collection.json`

## Ambiente e execucao

- Data da execucao: `2026-05-14 19:18:36 -03:00`
- Java: `21`
- Comando de validacao: `.\.tools\apache-maven-3.9.9\bin\mvn.cmd test`
- Resultado da suite: `BUILD SUCCESS`

---

## Parte 1 - Teste Funcional

### 1. Divisao valida

- Requisicao: `POST /calculadora/divisao`
- Body:

```json
{
  "valor1": 10,
  "valor2": 2
}
```

- Resultado obtido:
  - Status code: `200 OK`
  - Resultado: `5.0`
  - Mensagem: `Operacao realizada com sucesso.`

Evidencia:

```json
{
  "mensagem": "Operacao realizada com sucesso.",
  "resultado": 5.0,
  "operacao": "divisao"
}
```

Analise: comportamento correto. O status code e o valor retornado estao coerentes com a operacao solicitada.

### 2. Divisao por zero

- Requisicao: `POST /calculadora/divisao`
- Body:

```json
{
  "valor1": 10,
  "valor2": 0
}
```

- Resultado obtido:
  - Status code: `400 Bad Request`
  - Erro: `Divisao por zero nao e permitida.`

Evidencia:

```json
{
  "erro": "Divisao por zero nao e permitida."
}
```

Analise: o tratamento de erro esta correto. A API bloqueia a operacao invalida e devolve mensagem clara.

### 3. Multiplicacao

- Requisicao: `POST /calculadora/multiplicacao`
- Body:

```json
{
  "valor1": 6,
  "valor2": 7
}
```

- Resultado obtido:
  - Status code: `200 OK`
  - Resultado: `42.0`
  - Mensagem: `Operacao realizada com sucesso.`

Evidencia:

```json
{
  "mensagem": "Operacao realizada com sucesso.",
  "resultado": 42.0,
  "operacao": "multiplicacao"
}
```

Analise: comportamento correto. O calculo e o status code estao consistentes.

---

## Parte 2 - Teste Exploratorio

JSON valido utilizado:

```json
{
  "nome": "Maria Silva",
  "email": "maria.silva@example.com",
  "idade": 29
}
```

### 1. Parametro invalido em `/usuarios`

- Requisicao: `POST /usuarios?perfil=admin`
- Resultado obtido:
  - Status code: `400 Bad Request`
  - Erro: `Parametro 'perfil' nao e suportado para /usuarios.`

Evidencia:

```json
{
  "erro": "Parametro 'perfil' nao e suportado para /usuarios."
}
```

Analise: a API trata o erro corretamente. O payload JSON estava valido, mas o parametro nao era aceito para esse recurso, e a resposta foi clara.

### 2. Metodo `DELETE /usuarios`

- Requisicao: `DELETE /usuarios`
- Resultado obtido:
  - Status code: `405 Method Not Allowed`
  - Header `Allow`: `GET, POST`
  - Erro: `Metodo DELETE nao suportado para /usuarios.`

Evidencia:

```json
{
  "erro": "Metodo DELETE nao suportado para /usuarios."
}
```

Analise: a API rejeita o metodo inadequado com status code correto e indica quais metodos sao suportados.

Conclusao da parte exploratoria: sim, a API trata os erros corretamente e retorna mensagens claras.

---

## Parte 3 - Teste de Regressao

### 1. `GET /produtos?categoria=vestuario`

- Resultado obtido:
  - Status code: `200 OK`
  - Total retornado: `2`
  - Itens:
    - `Camiseta basica`
    - `Calca jeans`

Evidencia:

```json
{
  "total": 2,
  "produtos": [
    {
      "id": 1,
      "nome": "Camiseta basica",
      "categoria": "vestuario",
      "preco": 49.9
    },
    {
      "id": 2,
      "nome": "Calca jeans",
      "categoria": "vestuario",
      "preco": 129.9
    }
  ]
}
```

### 2. `GET /produtos`

- Resultado obtido:
  - Status code: `200 OK`
  - Total retornado: `4`
  - Categorias presentes: `vestuario`, `eletronicos`, `livros`

Evidencia:

```json
{
  "total": 4,
  "produtos": [
    {
      "id": 1,
      "nome": "Camiseta basica",
      "categoria": "vestuario",
      "preco": 49.9
    },
    {
      "id": 2,
      "nome": "Calca jeans",
      "categoria": "vestuario",
      "preco": 129.9
    },
    {
      "id": 3,
      "nome": "Fone bluetooth",
      "categoria": "eletronicos",
      "preco": 199.9
    },
    {
      "id": 4,
      "nome": "Livro de testes de software",
      "categoria": "livros",
      "preco": 79.9
    }
  ]
}
```

### 3. Verificacao de nao regressao

Depois da implementacao de `/produtos`, as funcionalidades anteriores continuaram operando:

- `POST /calculadora/multiplicacao` -> `200 OK`, resultado `15.0`
- `GET /status` -> `200 OK`, status `ok`

Analise: nao houve quebra nas funcionalidades anteriores. O comportamento do catalogo de produtos foi adicionado sem regressao observada nos endpoints ja existentes.

---

## Parte 4 - Teste Nao Funcional

Endpoint executado: `GET /status`

Foram feitas 10 chamadas consecutivas. Tempos observados:

- Tentativa 1: `3 ms`
- Tentativa 2: `2 ms`
- Tentativa 3: `2 ms`
- Tentativa 4: `2 ms`
- Tentativa 5: `2 ms`
- Tentativa 6: `2 ms`
- Tentativa 7: `1 ms`
- Tentativa 8: `2 ms`
- Tentativa 9: `2 ms`
- Tentativa 10: `2 ms`

Resumo:

- Menor tempo: `1 ms`
- Maior tempo: `3 ms`
- Media: `2,0 ms`
- Consistencia funcional: `10/10` respostas com `200 OK` e body contendo `status: "ok"`

Exemplo de evidencia:

```json
{
  "status": "ok",
  "uptime_ms": 523,
  "timestamp": "2026-05-14T22:18:36.252929900Z"
}
```

Analise: o endpoint respondeu de forma consistente e com baixa latencia no ambiente local. A variacao de tempo foi pequena e nao houve falha em nenhuma chamada.

Observacao: a primeira chamada de alguns cenarios pode levar mais tempo por aquecimento da JVM e inicializacao de estruturas internas. Depois disso, os tempos ficaram estaveis.

---

## Conclusao final

A API implementada atende aos cenarios solicitados:

- Calculadora com divisao valida, divisao por zero tratada e multiplicacao correta
- Tratamento exploratorio de `/usuarios` com erros claros
- Listagem e filtro de produtos funcionando
- Nenhuma regressao observada nos endpoints anteriores
- Endpoint `/status` consistente e rapido em execucao local

Status final: `APROVADO nos cenarios executados`
