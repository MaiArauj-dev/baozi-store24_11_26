package com.baozi_store.controller;

import com.baozi_store.model.Pedido;
import com.baozi_store.model.Produto;
import com.baozi_store.repository.ClienteRepository;
import com.baozi_store.repository.PedidoRepository;
import com.baozi_store.repository.ProdutoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/pedidos")
public class PedidoController {

    private final PedidoRepository pedidoRepository;
    private final ClienteRepository clienteRepository;
    private final ProdutoRepository produtoRepository;

    public PedidoController(PedidoRepository pedidoRepository,
                            ClienteRepository clienteRepository,
                            ProdutoRepository produtoRepository) {
        this.pedidoRepository = pedidoRepository;
        this.clienteRepository = clienteRepository;
        this.produtoRepository = produtoRepository;
    }

    @PostMapping
    public ResponseEntity<?> criar(@RequestBody Pedido pedido) {
        if (pedido.getClienteId() == null || !clienteRepository.existsById(pedido.getClienteId())) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Cliente não encontrado.");
        }
        if (pedido.getProdutoId() == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Produto não encontrado.");
        }
        if (pedido.getQuantidade() == null || pedido.getQuantidade() <= 0) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Quantidade deve ser maior que zero.");
        }

        Optional<Produto> produtoOpt = produtoRepository.findById(pedido.getProdutoId());
        if (produtoOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Produto não encontrado.");
        }

        Produto produto = produtoOpt.get();
        int estoqueAtual = produto.getQuantidadeEstoque() != null ? produto.getQuantidadeEstoque() : 0;

        if (estoqueAtual < pedido.getQuantidade()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body("Estoque insuficiente. Disponível: " + estoqueAtual);
        }

        produto.setQuantidadeEstoque(estoqueAtual - pedido.getQuantidade());
        produtoRepository.save(produto);

        Pedido salvo = pedidoRepository.save(pedido);
        return ResponseEntity.status(HttpStatus.CREATED).body(salvo);
    }

    @GetMapping
    public ResponseEntity<List<Pedido>> listarTodos() {
        return ResponseEntity.ok(pedidoRepository.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Pedido> buscarPorId(@PathVariable Long id) {
        return pedidoRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> atualizar(@PathVariable Long id, @RequestBody Pedido dados) {
        Optional<Pedido> pedidoOpt = pedidoRepository.findById(id);
        if (pedidoOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Pedido pedido = pedidoOpt.get();

        Long novoClienteId = dados.getClienteId() != null ? dados.getClienteId() : pedido.getClienteId();
        Long novoProdutoId = dados.getProdutoId() != null ? dados.getProdutoId() : pedido.getProdutoId();
        Integer novaQuantidade = dados.getQuantidade() != null ? dados.getQuantidade() : pedido.getQuantidade();

        if (!clienteRepository.existsById(novoClienteId)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Cliente não encontrado.");
        }
        if (novaQuantidade == null || novaQuantidade <= 0) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Quantidade deve ser maior que zero.");
        }

        Optional<Produto> novoProdutoOpt = produtoRepository.findById(novoProdutoId);
        if (novoProdutoOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Produto não encontrado.");
        }

        Produto produtoAntigo = produtoRepository.findById(pedido.getProdutoId()).orElse(null);
        Produto novoProduto = novoProdutoOpt.get();

        int qtdAntiga = pedido.getQuantidade() != null ? pedido.getQuantidade() : 0;

        if (produtoAntigo != null && produtoAntigo.getId().equals(novoProduto.getId())) {
            int estoqueDisponivel = (novoProduto.getQuantidadeEstoque() != null ? novoProduto.getQuantidadeEstoque() : 0) + qtdAntiga;
            if (estoqueDisponivel < novaQuantidade) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body("Estoque insuficiente. Disponível: " + estoqueDisponivel);
            }
            novoProduto.setQuantidadeEstoque(estoqueDisponivel - novaQuantidade);
            produtoRepository.save(novoProduto);
        } else {
            int estoqueNovo = novoProduto.getQuantidadeEstoque() != null ? novoProduto.getQuantidadeEstoque() : 0;
            if (estoqueNovo < novaQuantidade) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body("Estoque insuficiente. Disponível: " + estoqueNovo);
            }
            if (produtoAntigo != null) {
                int estoqueAntigo = produtoAntigo.getQuantidadeEstoque() != null ? produtoAntigo.getQuantidadeEstoque() : 0;
                produtoAntigo.setQuantidadeEstoque(estoqueAntigo + qtdAntiga);
                produtoRepository.save(produtoAntigo);
            }
            novoProduto.setQuantidadeEstoque(estoqueNovo - novaQuantidade);
            produtoRepository.save(novoProduto);
        }

        pedido.setClienteId(novoClienteId);
        pedido.setProdutoId(novoProdutoId);
        pedido.setQuantidade(novaQuantidade);

        return ResponseEntity.ok(pedidoRepository.save(pedido));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletar(@PathVariable Long id) {
        Optional<Pedido> pedidoOpt = pedidoRepository.findById(id);
        if (pedidoOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Pedido pedido = pedidoOpt.get();
        produtoRepository.findById(pedido.getProdutoId()).ifPresent(produto -> {
            int estoqueAtual = produto.getQuantidadeEstoque() != null ? produto.getQuantidadeEstoque() : 0;
            int qtdPedido = pedido.getQuantidade() != null ? pedido.getQuantidade() : 0;
            produto.setQuantidadeEstoque(estoqueAtual + qtdPedido);
            produtoRepository.save(produto);
        });

        pedidoRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}