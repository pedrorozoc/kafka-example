package bistro.shared.reprocessing;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dlt")
@RequiredArgsConstructor
public class DltReprocessingController {

    private final DltReprocessingService dltReprocessingService;

    @PostMapping("/reprocess")
    public ResponseEntity<String> reprocess(){
        dltReprocessingService.start();
        return ResponseEntity.ok("DLT-REPROCESSING STARTED");
    }

    @PostMapping("/stop")
    public ResponseEntity<String> stop(){
        dltReprocessingService.stop();
        return ResponseEntity.ok("DLT-REPROCESSING STOPPED");
    }
}
