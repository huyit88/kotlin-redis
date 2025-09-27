# Challenge: Publish/Subscribe Chat Room

## Goal

Use Redis **PUB/SUB** to implement a simple chat room system.

## APIs to implement

* `subscribe(room: String, listener: (user: String, msg: String) -> Unit)`

  * Join a room and listen for messages.
* `publish(room: String, user: String, msg: String)`

  * Send a message to everyone subscribed.
* `unsubscribe(room: String)`

  * Leave the room and stop receiving messages.

## Requirements

* Each chat room = Redis channel, e.g. `chat:room:{roomId}`.
* Publishing should prepend the username to the message, e.g. `"alice: hello"`.
* Subscribers must continuously listen for new messages until they unsubscribe or close.
* Multiple subscribers on different JVMs / processes should all get the same messages.
* Must handle multiple rooms (channels) at once.

## Example flow

1. `subscribe("lobby")` → client prints all messages it receives.
2. `publish("lobby","alice","hi!")` → all subscribers in `lobby` see `alice: hi!`.
3. Another client publishes `"bob: hello"`, everyone sees it.
4. Call `unsubscribe("lobby")` → stop receiving.
