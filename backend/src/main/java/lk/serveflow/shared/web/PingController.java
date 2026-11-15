package lk.serveflow.shared.web;

import java.time.Instant;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public endpoint the frontend uses to confirm it can reach the API. */
@RestController
@RequestMapping("/api/v1/public")
class PingController {

    record PingResponse(String status, Instant serverTime) {
    }

    @GetMapping("/ping")
    PingResponse ping() {
        return new PingResponse("ok", Instant.now());
    }
}
