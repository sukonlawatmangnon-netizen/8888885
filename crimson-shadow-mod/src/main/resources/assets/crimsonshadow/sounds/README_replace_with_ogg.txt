Replace vanilla layers with your own .ogg:
1) put e.g. rush_dash.ogg in assets/crimsonshadow/sounds/custom/
2) edit assets/crimsonshadow/sounds.json, change the entry of "rush_dash" to:
   {"sounds": [{"name": "crimsonshadow:custom/rush_dash", "volume": 1.0}]}
(no 'type':'event' for own files). Each logical sound has up to 3 layers: name, name_b, name_c.
