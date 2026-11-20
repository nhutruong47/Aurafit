package com.aurafit.business.advertisement.dto;

import com.aurafit.business.advertisement.entity.AdPosition;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class AdvertisementRequest {
    @NotBlank(message = "Name is required")
    private String name;

    private String description;

    @NotBlank(message = "Image URL is required")
    private String imageUrl;

    /**
     * Banner link: empty, an absolute http(s) URL, or an internal path such as /events/tet.
     * Rejects javascript:/data: URLs and protocol-relative or backslash tricks (//host, /\host).
     */
    @Pattern(regexp = "(?i)^$|^https?://[^\\s\\\\]+$|^/(?![/\\\\])[^\\s\\\\]*$",
            message = "targetUrl phải là liên kết http(s) hoặc đường dẫn nội bộ bắt đầu bằng /")
    private String targetUrl;

    @NotNull(message = "Position is required")
    private AdPosition position;

    private Boolean isActive = true;
    
    private Integer displayOrder = 0;
}
