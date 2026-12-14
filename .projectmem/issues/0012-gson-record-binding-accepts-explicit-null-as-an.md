# #0012 Gson record binding accepts explicit null as an absent vanilla layer, dyeable or color field. malformedLayersRetainSourceContext fails.

- 2026-12-14T13:40:21Z `issue`: Gson record binding accepts explicit null as an absent vanilla layer, dyeable or color field. malformedLayersRetainSourceContext fails.
- 2026-12-14T13:42:20Z `attempt`: Reject explicit nulls before binding optional fields. :library:test now passes including malformedLayersRetainSourceContext. (worked)
- 2026-12-14T13:42:23Z `fix`: Verified explicit null, empty layers and malformed dye values fail with the source path while all three client pack hashes match.
