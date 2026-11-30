package com.example.comparadorhuella.lab.controller;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.example.comparadorhuella.lab.model.CatalogDatasetItem;
import com.example.comparadorhuella.lab.model.DatasetDto;
import com.example.comparadorhuella.lab.model.DatasetImportResult;
import com.example.comparadorhuella.lab.service.DatasetManagementService;

@RestController
@RequestMapping("/api/lab")
public class LabDatasetController {

    private final DatasetManagementService datasetService;

    public LabDatasetController(DatasetManagementService datasetService) {
        this.datasetService = datasetService;
    }

    @GetMapping("/catalog")
    public List<CatalogDatasetItem> catalog() {
        return datasetService.listCatalogWithStatus();
    }

    @PostMapping("/catalog/{code}/import")
    public DatasetImportResult importFromCatalog(
            @PathVariable String code,
            @RequestParam(required = false) Integer maxSamples) {
        return datasetService.importCatalogDataset(code, maxSamples);
    }

    @GetMapping("/datasets")
    public List<DatasetDto> listDatasets() {
        return datasetService.listDatasets();
    }

    @PostMapping(value = "/datasets/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DatasetImportResult uploadDataset(
            @RequestParam("files") List<MultipartFile> files,
            @RequestParam(value = "datasetName", required = false) String datasetName,
            @RequestParam(value = "datasetCode", required = false) String datasetCode,
            @RequestParam(value = "dpi", defaultValue = "500") double dpi) {
        return datasetService.importUploadedFiles(datasetName, datasetCode, dpi, files);
    }

    @DeleteMapping("/datasets/{id}")
    public ResponseEntity<Void> deleteDataset(@PathVariable Long id) {
        datasetService.deleteDataset(id);
        return ResponseEntity.noContent().build();
    }
}
