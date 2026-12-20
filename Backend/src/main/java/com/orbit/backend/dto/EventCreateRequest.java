package com.orbit.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public record EventCreateRequest(
		@NotBlank(message = "Enter an event name.")
		@Size(max = 120, message = "Event name must be 120 characters or fewer.")
		String name,

		@Size(max = 2000, message = "Event details must be 2000 characters or fewer.")
		String details,

		@NotNull(message = "Choose a start date and time.")
		Instant startsAt,

		@NotNull(message = "Choose an end date and time.")
		Instant endsAt,

		@PositiveOrZero(message = "Reminder minutes must be zero or more.")
		@Max(value = 525600, message = "Reminder cannot be more than one year before the event.")
		Integer remindBeforeMinutes,

		@Size(max = 20, message = "An event can have up to 20 tags.")
		List<@NotNull(message = "Tag names cannot be null.") @NotBlank(message = "Tag names cannot be blank.") @Size(max = 40, message = "Tag names must be 40 characters or fewer.") String> tags,

		@Size(max = 3, message = "An event can have up to 3 links.")
		List<@NotNull(message = "Links cannot be null.") @Valid EventLinkRequest> links,

		@Size(max = 20, message = "An event can have up to 20 preparation tasks.")
		List<@NotNull(message = "Preparation tasks cannot be null.") @Valid PreparationTaskRequest> prepTasks
) {
	public EventCreateRequest {
		name = name == null ? null : name.trim();
		details = details == null ? null : details.trim();
		tags = tags == null ? List.of() : tags.stream()
				.map(tag -> tag == null ? null : tag.trim())
				.distinct()
				.toList();
		links = links == null ? List.of() : new ArrayList<>(links);
		prepTasks = prepTasks == null ? List.of() : new ArrayList<>(prepTasks);
	}

	public record EventLinkRequest(
			@NotBlank(message = "Enter a link label.")
			@Size(max = 80, message = "Link labels must be 80 characters or fewer.")
			String label,

			@NotBlank(message = "Enter a link URL.")
			@Size(max = 2048, message = "Link URLs must be 2048 characters or fewer.")
			@Pattern(regexp = "^https?://[^\\s]+$", message = "Enter an http or https URL.")
			String url
	) {
		public EventLinkRequest {
			label = label == null ? null : label.trim();
			url = url == null ? null : url.trim();
		}
	}

	public record PreparationTaskRequest(
			java.util.UUID id,

			@NotBlank(message = "Enter a preparation task name.")
			@Size(max = 120, message = "Preparation task name must be 120 characters or fewer.")
			String name,

			Boolean completed
	) {
		public PreparationTaskRequest {
			name = name == null ? null : name.trim();
		}
	}
}
