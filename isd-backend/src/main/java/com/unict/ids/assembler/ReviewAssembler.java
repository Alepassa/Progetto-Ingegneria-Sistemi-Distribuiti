package com.unict.ids.assembler;

import com.unict.ids.domain.Review;
import com.unict.ids.dto.ReviewDTO;
import org.springframework.stereotype.Component;

@Component
public class ReviewAssembler {

    public ReviewDTO toDTO(Review r) {
        return new ReviewDTO(
            r.getId(),
            r.getUsername(),
            r.getBody(),
            r.getRating(),
            r.getCreatedAt()
        );
    }
}