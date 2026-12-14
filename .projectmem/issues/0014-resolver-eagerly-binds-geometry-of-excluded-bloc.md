# #0014 Resolver eagerly binds geometry of excluded Blockbench cubes. Historical skip traversed references without requiring face data.

- 2026-12-14T13:46:04Z `issue`: Resolver eagerly binds geometry of excluded Blockbench cubes. Historical skip traversed references without requiring face data.
- 2026-12-14T13:47:04Z `attempt`: Resolver consumes hidden UUIDs while binding properties and faces only for exported nodes. (worked)
- 2026-12-14T13:47:07Z `fix`: inlineAndReferencedGroupsProduceTheSamePack now passes for excluded geometry and still rejects repeated cube UUIDs. Pack hashes match.
