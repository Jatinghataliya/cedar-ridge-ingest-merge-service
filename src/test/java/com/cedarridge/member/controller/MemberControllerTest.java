package com.cedarridge.member.controller;

import com.cedarridge.common.exception.GlobalExceptionHandler;
import com.cedarridge.member.service.MemberQueryService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MemberControllerTest {
    private final MemberQueryService service = mock(MemberQueryService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new MemberController(service))
        .setControllerAdvice(new GlobalExceptionHandler())
        .build();

    @Test
    void rejectsNegativePageAndOutOfRangePageSize() throws Exception {
        mvc.perform(get("/api/v1/members").param("page", "-1"))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/members").param("size", "101"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void acceptsStandardSpringSortParameters() throws Exception {
        when(service.search(any(), any(), any(), any(), any(), any(), any(), any(Pageable.class)))
            .thenReturn(Page.empty(PageRequest.of(2, 15, Sort.by(Sort.Direction.DESC, "lastName"))));

        mvc.perform(get("/api/v1/members")
                .param("page", "2")
                .param("size", "15")
                .param("sort", "lastName,desc"))
            .andExpect(status().isOk());

        verify(service).search(isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
            argThat(pageable -> pageable.getPageNumber() == 2
                && pageable.getPageSize() == 15
                && pageable.getSort().getOrderFor("lastName").getDirection().isDescending()));
    }
}
