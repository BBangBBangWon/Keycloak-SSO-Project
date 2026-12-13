package com.example.service_b;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class ScheduleController {

    private static final List<Schedule> schedules =
            new CopyOnWriteArrayList<>();

    private static final AtomicLong idGenerator = new AtomicLong(1);

    private String getUsername(Principal principal) {
        if (principal instanceof OAuth2AuthenticationToken token) {
            String username =
                    token.getPrincipal().getAttribute("preferred_username");

            if (username != null && !username.isBlank()) {
                return username;
            }
        }
        return principal.getName();
    }

    @GetMapping("/")
    public String home(Model model, Principal principal) {
        model.addAttribute("schedules", schedules);
        model.addAttribute("username", getUsername(principal));
        model.addAttribute("today", LocalDate.now());
        return "schedule";
    }

    @PostMapping("/schedule/write")
    public String write(
            @RequestParam String title,
            @RequestParam String date,
            @RequestParam String content,
            @RequestParam String priority,
            Principal principal) {

        Schedule schedule = new Schedule(
                idGenerator.getAndIncrement(),
                title,
                LocalDate.parse(date),
                content,
                priority,
                getUsername(principal),
                false
        );

        schedules.add(schedule);

        return "redirect:/";
    }

    @PostMapping("/schedule/toggle/{id}")
    public String toggle(@PathVariable Long id) {
        for (Schedule schedule : schedules) {
            if (schedule.getId().equals(id)) {
                schedule.setCompleted(!schedule.isCompleted());
                break;
            }
        }

        return "redirect:/";
    }

    @PostMapping("/schedule/delete/{id}")
    public String delete(@PathVariable Long id) {
        schedules.removeIf(schedule ->
                schedule.getId().equals(id));

        return "redirect:/";
    }

    public static class Schedule {
        private Long id;
        private String title;
        private LocalDate date;
        private String content;
        private String priority;
        private String author;
        private boolean completed;

        public Schedule(Long id, String title, LocalDate date,
                        String content, String priority,
                        String author, boolean completed) {
            this.id = id;
            this.title = title;
            this.date = date;
            this.content = content;
            this.priority = priority;
            this.author = author;
            this.completed = completed;
        }

        public Long getId() { return id; }
        public String getTitle() { return title; }
        public LocalDate getDate() { return date; }
        public String getContent() { return content; }
        public String getPriority() { return priority; }
        public String getAuthor() { return author; }
        public boolean isCompleted() { return completed; }

        public void setCompleted(boolean completed) {
            this.completed = completed;
        }
    }
}
