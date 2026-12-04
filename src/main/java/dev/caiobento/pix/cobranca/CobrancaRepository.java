package dev.caiobento.pix.cobranca;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface CobrancaRepository extends JpaRepository<Cobranca, UUID> {

	Optional<Cobranca> findByTxid(String txid);

	/**
	 * Busca a cobrança travando a linha até o fim da transação (SELECT ... FOR UPDATE). Usado na
	 * devolução: duas devoluções da mesma cobrança ao mesmo tempo passam uma de cada vez, e a segunda
	 * já enxerga o valor que a primeira devolveu.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from Cobranca c where c.txid = :txid")
	Optional<Cobranca> findByTxidParaAtualizar(@Param("txid") String txid);

	/** Lote da conciliação: as mais antigas primeiro, no máximo 100 por rodada. */
	List<Cobranca> findTop100ByStatusAndCriadaEmBeforeOrderByCriadaEmAsc(StatusCobranca status, Instant antesDe);
}
