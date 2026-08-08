# Java Chat Room

A terminal-based, multithreaded client-server chat application built in Java, supporting multiple simultaneous clients with persistent chat history.

## How to Run

Requires Java.

**Running with IntelliJ IDEA:**
1. Run `Server.java` — this starts the server on port 6666.
2. Run `Client.java` — you can run multiple instances to simulate multiple users, each will prompt for a username.


## Features

- Multiple clients can connect and chat simultaneously using Java multithreading
- Each client is assigned a unique 5-digit ID
- Custom username input when joining the chat room
- Real-time message broadcasting to connected users
- Timestamp displayed for every message
- User join and leave notifications
- Chat history is saved to `chat_history.txt` and shown to new clients when they join


## Notes

- Server runs on `localhost` by default (same-machine testing only)
