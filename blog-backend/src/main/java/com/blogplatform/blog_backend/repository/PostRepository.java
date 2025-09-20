package com.blogplatform.blog_backend.repository;

import com.blogplatform.blog_backend.model.Post;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.List;
import java.util.Optional;

public interface PostRepository extends MongoRepository<Post, String> {
    List<Post> findByAuthorId(String authorId);
   // Optional<Post> findById(String id);


}
