# ZaloChat desktop design system

The visual direction is a restrained, content focused messenger with clear hierarchy. UI UX Pro Max's minimal desktop guidance informed the palette and spacing. FlatLaf provides native controls; `UiTheme` owns the colors and typography.

| Token | Light | Dark |
|---|---|---|
| Canvas | `#F5F7FB` | `#0F172A` |
| Surface | `#FFFFFF` | `#182235` |
| Navigation | `#F8FAFC` | `#152034` |
| Input | `#F1F5F9` | `#202C40` |
| Primary | `#2563EB` | `#2563EB` |
| Accent text/link | `#1D4ED8` | `#93C5FD` |
| Text | `#0F172A` | `#F1F5F9` |
| Secondary text | `#64748B` | `#94A3B8` |
| Border | `#E2E8F0` | `#334155` |
| Incoming bubble | `#E9EEF5` | `#263449` |
| Outgoing bubble | `#2563EB` | `#2563EB` |
| Selected | `#DBEAFE` | `#1E3A5F` |
| Hover | `#EFF6FF` | `#243249` |
| Success text | `#15803D` | `#4ADE80` |
| Error text | `#B91C1C` | `#F87171` |

Use the platform `SansSerif` fallback so Vietnamese renders without bundling a font. Main text is 14 px, secondary 12 px, titles 22–24 px. The spacing scale is 4, 8, 12, 16, 20, 24, 32 and 40 px. Conversation rows are 76 px high. Messages use 10–13 px interior padding and a 340 px text wrap limit; short text shrinks to its natural width. The composer grows from 52 to 104 px.

Navigation and common actions use small vector icons drawn by `UiIcon` from the component foreground. Emoji remain Unicode content in the picker and messages. Voice playback uses a truthful progress track; outgoing voice controls use white against the blue bubble.

The color map aims for WCAG AA text contrast. Success and error labels use darker light theme shades than the status dots. A complete pixel level contrast audit of every control state remains outstanding. Activity actions sit below the identity block, and Contacts metadata is stacked to fit the 320 px panel.
