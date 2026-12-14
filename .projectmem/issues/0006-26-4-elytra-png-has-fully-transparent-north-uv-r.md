# #0006 26.4 elytra.png has fully transparent north UV rectangle and a partial south silhouette. Single-sided item faces make spread wings vanish from the front. Native skull faces backwards in HEAD transform.

- 2026-12-14T13:00:37Z `issue`: 26.4 elytra.png has fully transparent north UV rectangle and a partial south silhouette. Single-sided item faces make spread wings vanish from the front. Native skull faces backwards in HEAD transform.
- 2026-12-14T13:03:14Z `attempt`: Reversed skull yaw and emitted reverse winding for wing cutouts. head2.png passes. spread2.png and foldside2.png show detached edge strips. (partial)
- 2026-12-14T13:06:52Z `attempt`: Corrected top and bottom wing UV orientation from ModelPart.Cube bytecode. front3.png no longer has detached strips. Native comparison shows scale discrepancy. (partial)
- 2026-12-14T13:08:43Z `attempt`: Apply AvatarRenderer 0.9375 scale to wing displays and WingsLayer 0.125 block offset. Verified elytra-back.png against native mannequin and spread-front.png. (worked)
- 2026-12-14T13:08:47Z `fix`: MCTest spread front/back, folded side, native head and mannequin comparison now show continuous wings, aligned shoulders and forward-facing skull. Official client fixture checks both windings.
