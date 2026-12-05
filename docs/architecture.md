# Architecture

See [ADR 001](adr/001-modular-monolith-hexagonal.md) for the decision and the rules. This page shows how a request travels through the layers.

## A goal: `POST /api/matches/{id}/events`

```mermaid
sequenceDiagram
    autonumber
    actor Operator as Operator panel
    participant Controller as MatchController<br/>(adapter.inbound.web)
    participant Service as MatchService<br/>(application)
    participant Store as «port» MatchStore<br/>(application)
    participant InMemory as InMemoryMatchStore<br/>(adapter.outbound.persistence)
    participant Match as Match<br/>(domain)
    participant Changes as «port» MatchChangePublisher<br/>(application)
    participant Refresher as ScoreboardRefresher<br/>(display.application)
    participant Hardware as «port» ScoreboardHardware<br/>(display.application)

    Operator->>Controller: POST /api/matches/{id}/events<br/>{ "id": "…", "team": "HOME" }
    Controller->>Service: recordGoal(matchId, eventId, HOME)
    Service->>Store: exclusively(matchId) { … }
    Store->>InMemory: (implemented by)
    activate InMemory
    InMemory->>Service: run the operation under the match lock
    Service->>InMemory: findById(matchId), findEventById(eventId)
    Service->>Match: scoreGoal(eventId, HOME, now)
    Match-->>Service: Goal(matchMinute = 23')
    Service->>InMemory: saveEventIfAbsent(goal)
    deactivate InMemory
    Service->>Changes: matchChanged(MatchChanged(view))
    Changes-->>Refresher: Spring application event
    Refresher->>Hardware: publish(ScoreboardState)
    Note over Hardware: NoOpScoreboardHardware today,<br/>an LED controller adapter later
    Service-->>Controller: RecordedGoal(created = true)
    Controller-->>Operator: 201 Created<br/>GoalResponse with matchMinute
```

Dependencies always point inwards: the controller calls the service, the service talks only to **port interfaces** (`MatchStore`, `MatchChangePublisher`), and Spring plugs in the adapters. The domain (`Match`) knows nothing about any of them.

## Layers

```mermaid
flowchart LR
    subgraph inbound[Inbound adapters]
        web[MatchController + DTOs]
    end
    subgraph app[Application]
        service[MatchService]
        store[«port» MatchStore]
        publisher[«port» MatchChangePublisher]
    end
    subgraph domain[Domain]
        match[Match, MatchClock, Score, MatchMinute]
    end
    subgraph outbound[Outbound adapters]
        inMemory[InMemoryMatchStore]
        springEvents[SpringMatchChangePublisher]
    end
    subgraph display[display feature]
        refresher[ScoreboardRefresher]
        hardware[«port» ScoreboardHardware]
        noop[NoOpScoreboardHardware]
    end

    web --> service
    service --> store
    service --> publisher
    service --> match
    inMemory -. implements .-> store
    springEvents -. implements .-> publisher
    springEvents -- event --> refresher
    refresher --> hardware
    noop -. implements .-> hardware
```
