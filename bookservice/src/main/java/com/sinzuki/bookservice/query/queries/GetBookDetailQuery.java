package com.sinzuki.bookservice.query.queries;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class GetBookDetailQuery {
    private String id;
}
