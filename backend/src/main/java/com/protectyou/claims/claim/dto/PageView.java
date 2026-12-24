package com.protectyou.claims.claim.dto;

import java.util.List;

public record PageView<T>(List<T> items, int page, int size, long totalItems, int totalPages) {
}
