# Vietnamese E-commerce Tagging System

A comprehensive tagging system for Vietnamese e-commerce products with automatic classification and categorization.

## Features

- Automatic product categorization
- Vietnamese text processing
- Tag suggestion system
- Category mapping
- Multi-level classification

## Installation

```bash
pip install -r requirements.txt
```

## Quick Start

```python
from vietnamese_tagging import VietnamEcommerceTagger

tagger = VietnamEcommerceTagger()
tags = tagger.generate_tags("Áo thun nam cotton 100%")
print(tags)
```

## Documentation

See `docs/` folder for detailed documentation.

## License

MIT License
