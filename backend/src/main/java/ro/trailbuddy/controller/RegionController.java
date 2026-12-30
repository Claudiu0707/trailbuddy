package ro.trailbuddy.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ro.trailbuddy.dto.TrailDtos.*;
import ro.trailbuddy.service.*;

import java.util.List;

/** Regions plus the small geography-adjacent endpoints: weather, place search and image upload. */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
class RegionController {
    private final RegionService regions;
    private final WeatherService weather;
    private final PlaceService places;
    private final StorageService storage;

    @GetMapping("/regions")
    List<RegionDto> list() {
        return regions.list();
    }

    @PostMapping("/regions")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    @ResponseStatus(HttpStatus.CREATED)
    RegionDto create(@Valid @RequestBody RegionRequest request) {
        return regions.create(request);
    }

    @GetMapping("/weather/regions/{id}")
    WeatherDto weather(@PathVariable Long id) {
        return weather.get(id);
    }

    @PostMapping("/weather/regions/{id}/refresh")
    WeatherDto refresh(@PathVariable Long id) {
        return weather.refresh(id);
    }

    @GetMapping("/geocode")
    List<PlaceDto> geocode(@RequestParam("q") @Size(max = 100) String query) {
        return places.search(query);
    }

    @PostMapping("/media/images")
    @ResponseStatus(HttpStatus.CREATED)
    UploadDto upload(@RequestParam MultipartFile file) {
        return new UploadDto(storage.storeImage(file));
    }
}
