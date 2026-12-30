---
affected_files: []
cycle_number: 2
mission_slug: kiblet-access-01MAZQMQ
reproduction_command:
reviewed_at: '2026-12-29T14:15:38Z'
reviewer_agent: reviewer-renata
wp_id: WP06
---

# WP06, round 2: from the second security look
1. Memory: with a heap of 512 MB, about 1,000 sign-ins with 200,000 bytes each, without a password, end in OutOfMemoryError; afterwards nothing answers until a restart (ruling 21).
2. The second look at the door leaves out empty content (`handleEmptyBody`), and nothing keeps a later address from reading the content in another way (ruling 22).
3. The stop takes 32 seconds while requests are held (ruling 23).
4. A placeholder that cannot be resolved in the refused settings of Tomcat ends in a stack trace.
