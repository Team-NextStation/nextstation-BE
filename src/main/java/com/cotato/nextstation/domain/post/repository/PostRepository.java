package com.cotato.nextstation.domain.post.repository;

import com.cotato.nextstation.domain.post.entity.Post;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PostRepository extends JpaRepository<Post, Long> {
}
