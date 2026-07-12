package com.example.shoppingmall.order;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Orders, Long> {

    List<Orders> findByMemberIdOrderByOrderDateDesc(Long memberId);
}
