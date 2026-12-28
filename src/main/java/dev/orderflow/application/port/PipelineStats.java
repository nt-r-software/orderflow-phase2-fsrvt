package dev.orderflow.application.port;

import dev.orderflow.application.model.Pipeline;

public interface PipelineStats {
    Pipeline current();
}
