# #0018 MCTest 26.4 renders the same XYZ and FIXED crest with different RGB samples in the head region. Check silhouette and per-face lighting against client conventions.

- 2026-12-14T14:19:59Z `issue`: MCTest 26.4 renders the same XYZ and FIXED crest with different RGB samples in the head region. Check silhouette and per-face lighting against client conventions.
- 2026-12-14T14:21:02Z `attempt`: Compared XYZ and FIXED PNG coverage against classic in [525,755) × [115,280). Both masks have 2800 front and 866 side pixels with zero XOR. RGB differences are face shading. 26.4 FaceBakery.calculateFacing reduces normals to Direction before display transforms. (worked)
- 2026-12-14T14:21:08Z `fix`: Resolved the geometry investigation with exact mask comparison and transformed vertex checks. Document remaining directional shading differences, without altering original UVs or colors.
