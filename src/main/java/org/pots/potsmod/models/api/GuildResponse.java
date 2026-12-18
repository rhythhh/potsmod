package org.pots.potsmod.models.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

public record GuildResponse(GuildMembers members) {
   public List<String> allUsernames() {
      return this.members == null
         ? List.of()
         : Stream.of(
               this.members.owner(), this.members.chief(), this.members.strategist(), this.members.captain(), this.members.recruiter(), this.members.recruit()
            )
            .filter(Objects::nonNull)
            .map(Map::keySet)
            .flatMap(Collection::stream)
            .toList();
   }
}
