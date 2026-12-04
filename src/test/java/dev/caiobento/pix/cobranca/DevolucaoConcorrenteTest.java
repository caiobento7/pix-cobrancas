package dev.caiobento.pix.cobranca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.RepeatedTest;
import org.springframework.http.MediaType;

import dev.caiobento.pix.TesteDeIntegracao;

class DevolucaoConcorrenteTest extends TesteDeIntegracao {

	/**
	 * Duas devoluções diferentes de 60,00 numa cobrança de 100,00, ao mesmo tempo: só uma cabe.
	 * Sem a trava na cobrança, as duas passavam e 120,00 eram devolvidos.
	 */
	@RepeatedTest(5)
	void devolucoesSimultaneasNaoPassamDoValorPago() throws Exception {
		String txid = criarCobranca("100.00");
		enviarWebhook(psp.simularPagamento(txid)).andExpect(status().isOk());
		String sufixo = txid.substring(0, 10);

		CountDownLatch largada = new CountDownLatch(1);
		ExecutorService pool = Executors.newFixedThreadPool(2);
		List<Future<Integer>> respostas = new ArrayList<>();
		for (String id : List.of("a" + sufixo, "b" + sufixo)) {
			respostas.add(pool.submit(() -> {
				largada.await();
				return api
					.perform(put("/cobrancas/{txid}/devolucoes/{id}", txid, id).contentType(MediaType.APPLICATION_JSON)
						.content("{\"valor\": \"60.00\", \"motivo\": \"Pedido cancelado\"}"))
					.andReturn()
					.getResponse()
					.getStatus();
			}));
		}
		largada.countDown();
		List<Integer> codigos = new ArrayList<>();
		for (Future<Integer> resposta : respostas) {
			codigos.add(resposta.get());
		}
		pool.shutdown();

		assertThat(codigos).containsExactlyInAnyOrder(201, 422);
		api.perform(get("/cobrancas/{txid}", txid))
			.andExpect(jsonPath("$.status").value("PAGA"))
			.andExpect(jsonPath("$.devolucoes.length()").value(1));
		assertThat(psp.devolucoesSolicitadas().keySet().stream().filter(id -> id.endsWith(sufixo))).hasSize(1);
	}
}
