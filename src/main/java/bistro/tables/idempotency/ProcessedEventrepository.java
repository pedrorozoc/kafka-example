package bistro.tables.idempotency;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ProcessedEventrepository extends JpaRepository<ProcessedEvent, UUID> {

}
