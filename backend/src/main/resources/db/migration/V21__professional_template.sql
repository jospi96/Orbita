-- Template "Professionale" (menu laterale) al posto di "Classico" per tutti. I colori scelti da un
-- salone restano i suoi; per tornare indietro basta scegliere "Classico" nelle impostazioni.

update theme_settings
set template = 'PROFESSIONALE'
where template = 'CLASSICO';

update sector_profile
set default_ui_template = 'PROFESSIONALE'
where default_ui_template = 'CLASSICO';

-- Palette nuova solo dove c'e' ancora quella iniziale, mai personalizzata.
update theme_settings
set primary_color    = '#0F5E5A',
    secondary_color  = '#17252B',
    background_color = '#F5F7F7',
    text_color       = '#1B2427',
    radius_px        = 8
where primary_color = '#4F46E5'
  and secondary_color = '#0EA5E9'
  and background_color = '#F5F6FA'
  and surface_color = '#FFFFFF'
  and text_color = '#1F2937'
  and radius_px = 12;
