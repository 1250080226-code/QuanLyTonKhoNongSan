const compare = (left, right) => left.localeCompare(right, 'vi', { numeric: true });
const ordered = entries => [...entries.values()].sort((left, right) => compare(left.name, right.name));

export function buildLocationHierarchy(locations, warehouseId) {
  const areas = new Map();
  let active = 0;
  let count = 0;
  for (const location of locations) {
    if (location.warehouseId !== warehouseId) continue;
    if (!areas.has(location.areaName)) areas.set(location.areaName, { name: location.areaName, racks: new Map() });
    const area = areas.get(location.areaName);
    if (!area.racks.has(location.rackName)) area.racks.set(location.rackName, { name: location.rackName, tiers: new Map() });
    const rack = area.racks.get(location.rackName);
    if (!rack.tiers.has(location.tierName)) rack.tiers.set(location.tierName, { name: location.tierName, locations: [] });
    rack.tiers.get(location.tierName).locations.push(location);
    count++;
    if (location.isActive) active++;
  }
  const result = ordered(areas).map(area => ({ name: area.name, racks: ordered(area.racks).map(rack => ({
    name: rack.name,
    tiers: ordered(rack.tiers).map(tier => ({ name: tier.name, locations: tier.locations.sort((left, right) => compare(left.code, right.code) || compare(left.id, right.id)) })),
  })) }));
  return { areas: result, totals: { areas: result.length, racks: result.reduce((sum, area) => sum + area.racks.length, 0), locations: count, active, inactive: count - active } };
}
