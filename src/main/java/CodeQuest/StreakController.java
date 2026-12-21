package CodeQuest;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * REST endpoints for Daily Coding Streaks. All logic lives in {@link StreakService}.
 *
 * GET  /api/streaks?player=          -> streak dashboard (target, streak, tokens, weekly calendar, rewards)
 * POST /api/streaks/target           -> change the daily coding target
 * POST /api/streaks/activity         -> record one coding activity for today
 * POST /api/streaks/protect          -> spend a protection token to repair a missed day
 */
@RestController
@RequestMapping("/api/streaks")
public class StreakController {

    private final StreakService streakService;

    public StreakController(StreakService streakService) {
        this.streakService = streakService;
    }

    @GetMapping
    public StreakService.StreakDashboard getDashboard(@RequestParam(required = false) String player) {
        return streakService.dashboard(player);
    }

    @PostMapping("/target")
    public StreakService.StreakDashboard setTarget(
            @RequestBody StreakService.StreakTargetRequest request) {
        if (request == null || request.dailyTarget() == null) {
            throw badRequest("dailyTarget is required.");
        }
        try {
            return streakService.setTarget(request.player(), request.dailyTarget());
        } catch (IllegalArgumentException exception) {
            throw badRequest(exception.getMessage());
        }
    }

    @PostMapping("/activity")
    public StreakService.StreakActivityResult recordActivity(
            @RequestBody StreakService.StreakActivityRequest request) {
        if (request == null) {
            throw badRequest("Request body is required.");
        }
        return streakService.recordActivity(request.player(), request.kind());
    }

    @PostMapping("/protect")
    public StreakService.StreakDashboard useProtection(
            @RequestBody StreakService.StreakProtectRequest request) {
        if (request == null) {
            throw badRequest("Request body is required.");
        }
        try {
            return streakService.useProtection(request.player());
        } catch (IllegalStateException exception) {
            throw badRequest(exception.getMessage());
        }
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiError> handleStatusException(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode())
                .body(new ApiError(exception.getReason()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleMalformedRequest() {
        return ResponseEntity.badRequest()
                .body(new ApiError("Request body is missing or invalid."));
    }
}
