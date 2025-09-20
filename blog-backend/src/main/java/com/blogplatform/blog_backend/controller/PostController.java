package com.blogplatform.blog_backend.controller;

import com.blogplatform.blog_backend.model.Post;
import com.blogplatform.blog_backend.model.User;
import com.blogplatform.blog_backend.repository.PostRepository;
import com.blogplatform.blog_backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/posts")
public class PostController {

    private final PostRepository postRepository;
    private final UserRepository userRepository;
    private final String uploadDir = "uploads";



    public PostController(PostRepository postRepository, UserRepository userRepository) {
        this.postRepository = postRepository;
        this.userRepository = userRepository;
    }

    // ---------------- CREATE POST WITH IMAGE ----------------
//    @PostMapping("/create")
//    public Post createPost(@RequestParam("title") String title,
//                           @RequestParam("content") String content,
//                           @RequestParam(value = "image", required = false) MultipartFile imageFile) throws IOException {
//
//        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
//        if (auth == null || !auth.isAuthenticated()) {
//            throw new RuntimeException("Unauthorized");
//        }
//
//        String email = auth.getName(); // comes from JWT (email)
//
//// 🔹 Fetch user details from DB
//        User user = userRepository.findByEmail(email)
//                .orElseThrow(() -> new RuntimeException("User not found"));
//
//        Post post = new Post();
//        post.setTitle(title);
//        post.setContent(content);
//        post.setAuthorId(user.getEmail());   // store email as ID
//        post.setAuthorName(user.getName());  // ✅ real name from DB
//        post.setCreatedAt(LocalDateTime.now());
//        post.setUpdatedAt(LocalDateTime.now());
//
//
//        if (imageFile != null && !imageFile.isEmpty()) {
//            String originalFilename = StringUtils.cleanPath(imageFile.getOriginalFilename());
//            String fileExtension = originalFilename.substring(originalFilename.lastIndexOf("."));
//            String newFileName = UUID.randomUUID().toString() + fileExtension;
//
//            // Ensure uploadDir exists
//            File uploadPath = new File(uploadDir);
//            if (!uploadPath.exists()) {
//                uploadPath.mkdirs();
//            }
//
//            File dest = new File(uploadPath, newFileName);
//            imageFile.transferTo(dest);
//            post.setImageUrl("/images/" + newFileName);
//        }
//
//
//        return postRepository.save(post);
//    }
    // Add this at the top of your PostController


    @PostMapping("/create")
    public Post createPost(@RequestParam("title") String title,
                           @RequestParam("content") String content,
                           @RequestParam(value = "image", required = false) MultipartFile imageFile) throws IOException {

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new RuntimeException("Unauthorized");
        }

        String email = auth.getName(); // email from JWT

        // Fetch user details from DB
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Post post = new Post();
        post.setTitle(title);
        post.setContent(content);
        post.setAuthorId(user.getEmail());   // store email as ID
        post.setAuthorName(user.getName());  // real name
        post.setCreatedAt(LocalDateTime.now());
        post.setUpdatedAt(LocalDateTime.now());

        // Handle image upload
        if (imageFile != null && !imageFile.isEmpty()) {
            String originalFilename = StringUtils.cleanPath(imageFile.getOriginalFilename());
            String fileExtension = originalFilename.substring(originalFilename.lastIndexOf("."));
            String newFileName = UUID.randomUUID().toString() + fileExtension;

            // Ensure uploadDir exists
            Path uploadPath = Paths.get(uploadDir);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            // Save file
            Path filePath = uploadPath.resolve(newFileName);
            Files.copy(imageFile.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

            // Store accessible URL in DB
            post.setImageUrl("/uploads/" + newFileName);
        }

        return postRepository.save(post);
    }
    @GetMapping
    public List<Post> getAllPosts() {
        return postRepository.findAll();
    }

    @GetMapping("{id}")
    public ResponseEntity<Post> getPostById(@PathVariable String id) {
        Optional<Post> post = postRepository.findById(id);
        return post.map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }



    // ---------------- GET POSTS BY AUTHOR ----------------
    @GetMapping("/author/{authorId}")
    public List<Post> getPostsByAuthor(@PathVariable String authorId) {
        return postRepository.findByAuthorId(authorId);
    }

    // ---------------- UPDATE POST ----------------
    @PutMapping("/{id}")
    public Post updatePost(@PathVariable String id,
                           @RequestParam("title") String title,
                           @RequestParam("content") String content,
                           @RequestParam(value = "image", required = false) MultipartFile imageFile) throws IOException {

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = auth.getName(); // email from JWT
        boolean isAdmin = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

        return postRepository.findById(id).map(post -> {
            if (!post.getAuthorId().equals(email) && !isAdmin) {
                throw new RuntimeException("You can only edit your own post!");
            }

            post.setTitle(title);
            post.setContent(content);
            post.setUpdatedAt(LocalDateTime.now());

            // Save new image if provided
            if (imageFile != null && !imageFile.isEmpty()) {
                String originalFilename = StringUtils.cleanPath(imageFile.getOriginalFilename());
                String fileExtension = originalFilename.substring(originalFilename.lastIndexOf("."));
                String newFileName = UUID.randomUUID().toString() + fileExtension;

                File dest = new File(uploadDir + File.separator + newFileName);
                try {
                    imageFile.transferTo(dest);
                    post.setImageUrl("/images/" + newFileName);
                } catch (IOException e) {
                    throw new RuntimeException("Failed to upload image");
                }
            }

            return postRepository.save(post);
        }).orElseThrow(() -> new RuntimeException("Post not found"));
    }


    // ---------------- DELETE POST ----------------
    @DeleteMapping("/{id}")
    public String deletePost(@PathVariable String id) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = auth.getName(); // email from JWT
        boolean isAdmin = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

        Post post = postRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Post not found"));

        // Allow delete if author or admin
        if (!post.getAuthorId().equals(email) && !isAdmin) {
            throw new RuntimeException("You can only delete your own post!");
        }

        postRepository.deleteById(id);
        return "Post deleted successfully!";
    }

}
