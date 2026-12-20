package com.orbit.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public record TaskCreateRequest(
		@NotBlank(message = "Enter a task name.")
		@Size(max = 120, message = "Task name must be 120 characters or fewer.")
		String name,

		@Size(max = 2000, message = "Description must be 2000 characters or fewer.")
		String description,

		UUID eventId,

		Instant deadline,

		@PositiveOrZero(message = "Reminder minutes must be zero or more.")
		@Max(value = 525600, message = "Reminder cannot be more than one year before the deadline.")
		Integer remindBeforeMinutes,

		@NotNull(message = "Choose a priority.")
		@Min(value = 1, message = "Priority must be between 1 and 3.")
		@Max(value = 3, message = "Priority must be between 1 and 3.")
		Integer priority,

		Boolean completed,

		@Size(max = 20, message = "A task can have up to 20 tags.")
		List<@NotNull(message = "Tag names cannot be null.") @NotBlank(message = "Tag names cannot be blank.") @Size(max = 40, message = "Tag names must be 40 characters or fewer.") String> tags,

		@Size(max = 3, message = "A task can have up to 3 links.")
		List<@NotNull(message = "Links cannot be null.") @Valid TaskLinkRequest> links
) {
	public TaskCreateRequest {
		name = name == null ? null : name.trim();
		description = description == null ? null : description.trim();
		if (deadline == null) {
			remindBeforeMinutes = null;
		}
		completed = completed != null && completed;
		tags = tags == null ? List.of() : tags.stream()
				.map(tag -> tag == null ? null : tag.trim())
				.distinct()
				.toList();
		links = links == null ? List.of() : new ArrayList<>(links);
	}

	public record TaskLinkRequest(
			@NotBlank(message = "Enter a link label.")
			@Size(max = 80, message = "Link labels must be 80 characters or fewer.")
			String label,

			@NotBlank(message = "Enter a link URL.")
			@Size(max = 2048, message = "Link URLs must be 2048 characters or fewer.")
			@Pattern(regexp = "^https?://[^\\s]+$", message = "Enter an http or https URL.")
			String url
	) {
		public TaskLinkRequest {
			label = label == null ? null : label.trim();
			url = url == null ? null : url.trim();
		}
	}
}
