package ro.trailbuddy.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import ro.trailbuddy.repository.GuideRepository;

import java.util.List;

@RestController
@RequestMapping("/api/v1/guides")
@RequiredArgsConstructor
class GuideController {
    private final GuideRepository guides;

    record GuideDto(String slug, String category, String title, String summary, List<String> steps) {}

    @GetMapping
    List<GuideDto> list() {
        return guides.findAllByOrderByPosition().stream()
                .map(g -> new GuideDto(g.getSlug(), g.getCategory(), g.getTitle(), g.getSummary(), g.getSteps()))
                .toList();
    }
}
